//! Verified, resumable-by-file downloads with one overall progress value.

use crate::error::{AppError, Result};
use futures_util::{StreamExt, TryStreamExt, stream};
use serde::de::DeserializeOwned;
use sha1::{Digest, Sha1};
use std::{
    collections::HashSet,
    io::Read,
    path::{Path, PathBuf},
    sync::atomic::{AtomicU64, Ordering},
    time::Duration,
};
use tokio::io::AsyncWriteExt;

const PARALLEL: usize = 12;
const ATTEMPTS: u32 = 3;

#[derive(Clone, Debug)]
pub struct Download {
    pub url: String,
    pub dest: PathBuf,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

impl Download {
    /// Files are only ever renamed into place once complete, so the size is enough
    /// day to day. A repair (`deep`) reads everything again.
    fn is_present(&self, deep: bool) -> bool {
        let Ok(meta) = std::fs::metadata(&self.dest) else { return false };
        if self.size.is_some_and(|size| size != meta.len()) {
            return false;
        }
        match &self.sha1 {
            Some(expected) if deep => sha1_of(&self.dest).is_ok_and(|actual| actual.eq_ignore_ascii_case(expected)),
            _ => true,
        }
    }
}

fn sha1_of(path: &Path) -> std::io::Result<String> {
    let mut file = std::fs::File::open(path)?;
    let mut hasher = Sha1::new();
    let mut buffer = vec![0; 128 * 1024];
    loop {
        let read = file.read(&mut buffer)?;
        if read == 0 {
            return Ok(hex(&hasher.finalize()));
        }
        hasher.update(&buffer[..read]);
    }
}

pub fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

/// Joins a path taken from downloaded metadata, refusing anything that leaves `root`.
pub fn safe_join(root: &Path, relative: &str) -> Result<PathBuf> {
    let ok = !relative.is_empty()
        && relative.split(['/', '\\']).all(|part| !part.is_empty() && part != "." && part != ".." && !part.contains(':'));
    if ok { Ok(root.join(relative.replace('/', "\\"))) } else { Err(AppError::User("badMetadata", relative.into())) }
}

/// Downloads what is missing. `progress` receives (bytes done, bytes to do).
pub async fn fetch_all(
    http: &reqwest::Client,
    items: Vec<Download>,
    deep: bool,
    progress: impl Fn(u64, u64) + Sync,
) -> Result<()> {
    let missing = tokio::task::spawn_blocking(move || {
        let mut seen = HashSet::new();
        items.into_iter().filter(|d| seen.insert(d.dest.clone()) && !d.is_present(deep)).collect::<Vec<_>>()
    })
    .await
    .map_err(std::io::Error::other)?;
    if missing.is_empty() {
        return Ok(());
    }
    let total: u64 = missing.iter().filter_map(|d| d.size).sum();
    tracing::info!("{} fichiers à télécharger ({} Mo)", missing.len(), total / 1024 / 1024);
    let done = AtomicU64::new(0);
    progress(0, total);
    stream::iter(missing)
        .map(|item| {
            let (done, progress) = (&done, &progress);
            async move {
                fetch(http, &item, |delta| {
                    // Wrapping: a failed attempt gives its bytes back with a negative delta.
                    let now = done.fetch_add(delta as u64, Ordering::Relaxed).wrapping_add(delta as u64);
                    progress(now.min(total), total);
                })
                .await
            }
        })
        .buffer_unordered(PARALLEL)
        .try_collect::<()>()
        .await
}

pub async fn fetch(http: &reqwest::Client, item: &Download, progress: impl Fn(i64)) -> Result<()> {
    let mut attempt = 1;
    loop {
        let mut received = 0;
        match try_fetch(http, item, &progress, &mut received).await {
            Ok(()) => return Ok(()),
            Err(err) => {
                progress(-received);
                let permanent = matches!(&err, AppError::Network(e) if e.status().is_some_and(|s| s.is_client_error()));
                if permanent || attempt == ATTEMPTS {
                    tracing::error!("échec de {} : {err}", item.url);
                    return Err(err);
                }
                tracing::warn!("nouvel essai de {} : {err}", item.url);
                tokio::time::sleep(Duration::from_millis(500 << attempt)).await;
                attempt += 1;
            }
        }
    }
}

async fn try_fetch(http: &reqwest::Client, item: &Download, progress: &impl Fn(i64), received: &mut i64) -> Result<()> {
    let mut response = http.get(&item.url).send().await?.error_for_status()?;
    if let Some(dir) = item.dest.parent() {
        tokio::fs::create_dir_all(dir).await?;
    }
    let mut part = item.dest.as_os_str().to_owned();
    part.push(".part");
    let part = PathBuf::from(part);
    let mut file = tokio::fs::File::create(&part).await?;
    let mut hasher = Sha1::new();
    while let Some(chunk) = response.chunk().await? {
        hasher.update(&chunk);
        file.write_all(&chunk).await?;
        *received += chunk.len() as i64;
        progress(chunk.len() as i64);
        #[cfg(test)]
        tests::slow_down(chunk.len()).await;
    }
    file.flush().await?;
    drop(file);
    let intact = item.size.is_none_or(|size| size as i64 == *received)
        && item.sha1.as_ref().is_none_or(|sha1| sha1.eq_ignore_ascii_case(&hex(&hasher.finalize())));
    if !intact {
        let _ = tokio::fs::remove_file(&part).await;
        return Err(AppError::User("checksum", item.url.clone()));
    }
    tokio::fs::rename(&part, &item.dest).await?;
    Ok(())
}

/// A JSON file kept on disk: read from there unless missing, unreadable or `refresh`.
pub async fn cached_json<T: DeserializeOwned>(http: &reqwest::Client, item: Download, refresh: bool) -> Result<T> {
    let read = || std::fs::read(&item.dest).ok().and_then(|bytes| serde_json::from_slice(&bytes).ok());
    if !refresh {
        if let Some(value) = read() {
            return Ok(value);
        }
    }
    match fetch(http, &item, |_| {}).await {
        Ok(()) => Ok(serde_json::from_slice(&tokio::fs::read(&item.dest).await?)?),
        // Offline: the previous copy is still good.
        Err(err @ AppError::Network(_)) => read().ok_or(err),
        Err(err) => Err(err),
    }
}

#[cfg(test)]
pub mod tests {
    use super::*;
    use tokio::io::AsyncReadExt;

    /// Real downloads must not fill the connection of someone who is playing: ZENTHRA_TEST_KBPS.
    pub async fn slow_down(bytes: usize) {
        if let Some(rate) = std::env::var("ZENTHRA_TEST_KBPS").ok().and_then(|v| v.parse::<f64>().ok()) {
            tokio::time::sleep(Duration::from_secs_f64(bytes as f64 * PARALLEL as f64 / (rate * 1024.0))).await;
        }
    }

    /// Minimal HTTP server: `answer` maps a request (head and body) to (status, body).
    pub async fn serve(answer: impl Fn(&str) -> (u16, String) + Send + Sync + 'static) -> String {
        let listener = tokio::net::TcpListener::bind("127.0.0.1:0").await.unwrap();
        let url = format!("http://{}", listener.local_addr().unwrap());
        let answer = std::sync::Arc::new(answer);
        tokio::spawn(async move {
            while let Ok((mut socket, _)) = listener.accept().await {
                let answer = answer.clone();
                tokio::spawn(async move {
                    let mut request = Vec::new();
                    let mut buffer = [0; 4096];
                    loop {
                        let read = socket.read(&mut buffer).await.unwrap_or(0);
                        request.extend_from_slice(&buffer[..read]);
                        let text = String::from_utf8_lossy(&request).to_string();
                        if let Some((head, body)) = text.split_once("\r\n\r\n") {
                            let length = head
                                .lines()
                                .find_map(|l| l.to_ascii_lowercase().strip_prefix("content-length:").map(|v| v.trim().parse().unwrap_or(0)))
                                .unwrap_or(0);
                            if body.len() >= length {
                                let (status, body) = answer(&text);
                                let reply = format!("HTTP/1.1 {status} X\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{body}", body.len());
                                let _ = socket.write_all(reply.as_bytes()).await;
                                let _ = socket.shutdown().await;
                                return;
                            }
                        }
                        if read == 0 {
                            return;
                        }
                    }
                });
            }
        });
        url
    }

    const HELLO: &str = "aaf4c61ddcc5e8a2dabede0f3b482cd9aea9434d";

    fn item(url: &str, dest: PathBuf) -> Download {
        Download { url: url.into(), dest, sha1: Some(HELLO.into()), size: Some(5) }
    }

    #[tokio::test]
    async fn downloads_checks_and_repairs() {
        let url = serve(|_| (200, "hello".into())).await;
        let dir = tempfile::tempdir().unwrap();
        let dest = dir.path().join("a/b.txt");
        let http = reqwest::Client::new();
        let last = std::sync::Mutex::new((0, 0));
        fetch_all(&http, vec![item(&url, dest.clone()), item(&url, dest.clone())], false, |d, t| *last.lock().unwrap() = (d, t)).await.unwrap();
        assert_eq!(*last.lock().unwrap(), (5, 5));
        // Same size, wrong content: only a repair notices.
        std::fs::write(&dest, "jello").unwrap();
        fetch_all(&http, vec![item(&url, dest.clone())], false, |_, _| {}).await.unwrap();
        assert_eq!(std::fs::read_to_string(&dest).unwrap(), "jello");
        fetch_all(&http, vec![item(&url, dest.clone())], true, |_, _| {}).await.unwrap();
        assert_eq!(std::fs::read_to_string(&dest).unwrap(), "hello");
    }

    #[tokio::test]
    async fn wrong_content_is_never_installed() {
        let url = serve(|_| (200, "jello".into())).await;
        let dir = tempfile::tempdir().unwrap();
        let dest = dir.path().join("b.txt");
        assert!(matches!(fetch(&reqwest::Client::new(), &item(&url, dest.clone()), |_| {}).await, Err(AppError::User("checksum", _))));
        assert!(!dest.exists());
    }

    #[test]
    fn metadata_paths_cannot_escape() {
        let root = Path::new("root");
        assert!(safe_join(root, "net/fabricmc/a.jar").is_ok());
        for bad in ["../a", "a/../../b", "C:/a", "/a", "a\\..\\..\\b", ""] {
            assert!(safe_join(root, bad).is_err(), "{bad}");
        }
    }
}
