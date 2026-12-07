#include "tux/runtime_layout.hpp"

namespace tux::runtime {

RuntimeLayout RuntimeLayout::under(const std::filesystem::path& appFilesDir) {
    RuntimeLayout p;
    p.root = appFilesDir / "tux-runtime";
    p.manifest = p.root / "manifest.json";
    p.box64Component = p.root / "box64";
    p.box64 = p.box64Component / "bin" / "box64";
    p.wine = p.root / "wine" / "bin" / "wine64";
    p.wineWrapper = p.root / "wine" / "bin" / "wine";
    p.guestRoot = p.root / "guest-rootfs";
    p.wineServer = p.root / "wine" / "bin" / "wineserver";
    p.prefix = p.root / "prefixes" / "hatred";
    p.dxvk = p.root / "graphics" / "dxvk";
    p.turnip = p.root / "graphics" / "turnip";
    p.logs = p.root / "logs";
    return p;
}

} // namespace tux::runtime
