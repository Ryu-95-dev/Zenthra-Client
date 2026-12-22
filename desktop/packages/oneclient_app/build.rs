fn main() {
    #[cfg(windows)]
    {
        let mut res = winresource::WindowsResource::new();
        res.set_icon("icons/icon.ico");

        let version = env!("CARGO_PKG_VERSION");
        res.set("CompanyName", "Zenthra");
        res.set("ProductName", "Zenthra");
        res.set("FileDescription", "Zenthra");
        res.set("LegalCopyright", "Zenthra, based on OneLauncher © Polyfrost (GPL-3.0)");
        res.set("OriginalFilename", "zenthra.exe");
        res.set("InternalName", "zenthra");
        res.set("FileVersion", version);
        res.set("ProductVersion", version);

        res.compile()
            .expect("failed to embed Windows icon resource");
    }
}
