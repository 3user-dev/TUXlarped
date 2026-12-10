#include "tux/runtime_layout.hpp"

namespace tux::runtime {

RuntimeLayout RuntimeLayout::under(const std::filesystem::path& appFilesDir) {
    RuntimeLayout p;
    p.root = appFilesDir / "tux";
    p.box64Component = p.root / "box64";
    p.box64 = p.box64Component / "box64";
    p.guestRoot = p.root / "rootfs";
    p.wineRoot = p.guestRoot / "opt" / "tux-wine";
    p.wine = p.wineRoot / "bin" / "wine";
    p.wineServer = p.wineRoot / "bin" / "wineserver";
    p.xkb = p.guestRoot / "usr" / "share" / "X11" / "xkb";
    p.prefix = p.root / "prefix";
    p.dxvk = p.root / "dxvk";
    p.turnip = p.root / "turnip";
    p.home = p.root / "home";
    p.tmp = p.root / "tmp";
    p.logs = p.root / "logs";
    return p;
}

} // namespace tux::runtime
