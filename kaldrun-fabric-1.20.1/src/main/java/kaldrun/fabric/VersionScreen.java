package kaldrun.fabric;

/** La rueda del ratón en Minecraft 1.20.1. */
abstract class VersionScreen extends InputScreen {

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        scrolled(x, y, amount);
        return true;
    }
}
