//! Zenthra has no server of its own: its version list, mod packs, artwork and client jars
//! are built into the launcher and answered here, at the address the rest of the code
//! already asks. Swapping in a real server later only means changing that address.

use oneclient_common::constants::EMBEDDED_HOST;
use reqwest::{Request, Response, StatusCode, header};

#[derive(rust_embed::RustEmbed)]
#[folder = "../../embedded/"]
struct Files;

pub(crate) fn answer(request: &Request) -> Option<Response> {
    let url = request.url();
    if url.host_str() != Some(EMBEDDED_HOST) {
        return None;
    }

    let path = percent_encoding::percent_decode_str(url.path().trim_start_matches('/')).decode_utf8_lossy();
    let reply = http::Response::builder();
    let reply = match Files::get(&path) {
        None => reply.status(StatusCode::NOT_FOUND).body(Vec::new()),
        Some(file) => {
            let etag: String = file.metadata.sha256_hash().iter().map(|byte| format!("{byte:02x}")).collect();
            let known = request.headers().get(header::IF_NONE_MATCH);
            if known.is_some_and(|value| value.as_bytes() == etag.as_bytes()) {
                reply.status(StatusCode::NOT_MODIFIED).body(Vec::new())
            } else {
                reply
                    .header(header::ETAG, etag)
                    .header(header::CONTENT_LENGTH, file.data.len())
                    .body(file.data.into_owned())
            }
        }
    };
    reply.ok().map(Response::from)
}

#[cfg(test)]
mod tests {
    use super::*;
    use reqwest::Method;

    fn get(url: &str) -> Request {
        Request::new(Method::GET, url.parse().unwrap())
    }

    #[test]
    fn only_answers_for_its_own_host() {
        assert!(answer(&get("https://api.modrinth.com/v2/search")).is_none());
        assert_eq!(answer(&get("https://embedded.zenthra/nope")).unwrap().status(), StatusCode::NOT_FOUND);
    }

    #[test]
    fn an_unchanged_file_is_not_sent_twice() {
        let url = "https://embedded.zenthra/oneclient/versions/metadata.json";
        let first = answer(&get(url)).unwrap();
        assert_eq!(first.status(), StatusCode::OK);

        let mut again = get(url);
        again.headers_mut().insert(header::IF_NONE_MATCH, first.headers()[header::ETAG].clone());
        assert_eq!(answer(&again).unwrap().status(), StatusCode::NOT_MODIFIED);
    }
}
