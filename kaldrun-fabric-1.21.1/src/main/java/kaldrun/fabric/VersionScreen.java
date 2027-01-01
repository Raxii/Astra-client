package kaldrun.fabric;

/** La rueda del ratón en Minecraft 1.21.1. */
abstract class VersionScreen extends InputScreen {

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        scrolled(x, y, vertical);
        return true;
    }
}
