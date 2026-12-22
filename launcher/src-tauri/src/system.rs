use crate::settings::Performance;
use serde::Serialize;

pub const MIN_MEMORY_MB: u32 = 2048;

#[derive(Serialize, Clone, Copy, Debug)]
#[serde(rename_all = "camelCase")]
pub struct SystemInfo {
    pub total_memory_mb: u32,
    pub cores: u32,
    pub min_memory_mb: u32,
    pub max_memory_mb: u32,
    pub recommended_memory_mb: u32,
    /// Above this, Windows and the other programs may run short of memory.
    pub warn_above_mb: u32,
    pub recommended_performance: Performance,
}

impl SystemInfo {
    pub fn detect() -> Self {
        let total_mb = match sysinfo::System::new() {
            Ok(mut sys) => {
                sys.refresh_memory();
                (sys.total_memory() / 1024 / 1024) as u32
            }
            Err(err) => {
                tracing::warn!("mémoire du PC inconnue : {err}");
                8192
            }
        };
        let cores = std::thread::available_parallelism().map_or(1, |n| n.get());
        Self::from_hardware(total_mb, cores as u32)
    }

    pub fn from_hardware(total: u32, cores: u32) -> Self {
        // Windows reports slightly less than the installed amount: round to whole GiB.
        let installed = (total + 512) / 1024 * 1024;
        let max = (installed.saturating_sub(2048)).max(MIN_MEMORY_MB);
        Self {
            total_memory_mb: total,
            cores,
            min_memory_mb: MIN_MEMORY_MB,
            max_memory_mb: max,
            recommended_memory_mb: (installed / 4 / 512 * 512).clamp(MIN_MEMORY_MB, 6144),
            warn_above_mb: (installed / 2).max(MIN_MEMORY_MB),
            recommended_performance: if installed <= 8192 || cores <= 4 {
                Performance::LowEnd
            } else if installed >= 16384 && cores >= 8 {
                Performance::Performance
            } else {
                Performance::Balanced
            },
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn recommendations_follow_the_hardware() {
        let small = SystemInfo::from_hardware(3900, 2);
        assert_eq!((small.recommended_memory_mb, small.max_memory_mb), (2048, 2048));
        assert_eq!(small.recommended_performance, Performance::LowEnd);

        let common = SystemInfo::from_hardware(16_300, 12);
        assert_eq!((common.recommended_memory_mb, common.warn_above_mb), (4096, 8192));
        assert_eq!(common.recommended_performance, Performance::Performance);

        // More memory than useful makes Java pauses longer, so the advice is capped.
        assert_eq!(SystemInfo::from_hardware(65_400, 24).recommended_memory_mb, 6144);
    }
}
