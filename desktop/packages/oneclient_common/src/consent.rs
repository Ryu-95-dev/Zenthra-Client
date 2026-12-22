/// Services of the project this launcher comes from: Zenthra never contacts them
const GATED_DOMAINS: &[&str] = &["polyfrost.org", "sentry.io", "zenthra.invalid"];

/// Zenthra has no online service of its own yet, so everything that needs one stays off
#[must_use]
pub const fn declined() -> bool {
    true
}

#[must_use]
pub fn blocks_url(url: &str) -> bool {
    is_gated_url(url)
}

#[must_use]
pub fn is_gated_url(url: &str) -> bool {
    url::Url::parse(url)
        .ok()
        .and_then(|parsed| parsed.host_str().map(is_gated_host))
        .unwrap_or(true)
}

#[must_use]
pub fn is_gated_host(host: &str) -> bool {
    let host = host.trim_end_matches('.').to_ascii_lowercase();

    GATED_DOMAINS
        .iter()
        .any(|domain| host == *domain || host.ends_with(&format!(".{domain}")))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn gates_polyfrost_services_and_the_crash_reporter() {
        for host in [
            "polyfrost.org",
            "plus.polyfrost.org",
            "PLUS.POLYFROST.ORG",
            "plus.polyfrost.org.",
            "o4511714343124992.ingest.us.sentry.io",
        ] {
            assert!(is_gated_host(host), "expected {host} to be gated");
        }
    }

    #[test]
    fn leaves_everything_else_alone() {
        for host in [
            "api.modrinth.com",
            "api.curseforge.com",
            "sessionserver.mojang.com",
            "api.minecraftservices.com",
            "www.gstatic.com",
            "github.com",
            "notpolyfrost.org",
            "polyfrost.org.attacker.com",
            "evil-sentry.io.attacker.com",
        ] {
            assert!(!is_gated_host(host), "unexpected gate on {host}");
        }
    }

    #[test]
    fn gates_urls_by_their_host() {
        assert!(is_gated_url("https://plus.polyfrost.org/account/login"));
        assert!(is_gated_url("wss://plus.polyfrost.org/websocket"));
        assert!(!is_gated_url("https://api.modrinth.com/v2/search"));
    }

    #[test]
    fn unparseable_urls_fail_closed() {
        assert!(is_gated_url("not a url"));
        assert!(is_gated_url(""));
        assert!(is_gated_url("file:///etc/hosts"));
    }
}
