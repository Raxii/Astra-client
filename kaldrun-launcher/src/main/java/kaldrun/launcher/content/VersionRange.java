package kaldrun.launcher.content;

import java.math.BigInteger;

/**
 * Intervalos de versiones de {@code fabric.mod.json}: {@code >=1.2}, {@code ~1.2.3}, {@code ^1.2}, {@code 1.2.x} o
 * {@code *}, separados por espacios si se deben cumplir todos.
 */
final class VersionRange {

    private VersionRange() {
    }

    static boolean matches(String range, String version) {
        for (String condition : range.strip().split("\\s+")) {
            if (!single(condition, version)) {
                return false;
            }
        }
        return true;
    }

    private static boolean single(String condition, String version) {
        if (condition.isEmpty() || condition.equals("*")) {
            return true;
        }
        String operator = condition.replaceFirst("^([<>=~^]*).*$", "$1");
        String wanted = condition.substring(operator.length());
        if (wanted.matches("(\\d+\\.)*[xX*]")) {
            String prefix = wanted.substring(0, wanted.length() - 1);
            return prefix.isEmpty() || (core(version) + ".").startsWith(prefix);
        }
        int order = compare(version, wanted);
        return switch (operator) {
            case "", "=" -> order == 0;
            case ">=" -> order >= 0;
            case ">" -> order > 0;
            case "<=" -> order <= 0;
            case "<" -> order < 0;
            case "~" -> order >= 0 && part(version, 0).equals(part(wanted, 0)) && part(version, 1).equals(part(wanted, 1));
            case "^" -> order >= 0 && part(version, 0).equals(part(wanted, 0));
            default -> true; // sintaxis desconocida: decide Fabric
        };
    }

    /** Sin la parte {@code -beta.1} ni la {@code +mc1.21}. */
    private static String core(String version) {
        return version.replaceFirst("[-+].*$", "");
    }

    private static String preRelease(String version) {
        String withoutBuild = version.replaceFirst("\\+.*$", "");
        int dash = withoutBuild.indexOf('-');
        return dash < 0 ? null : withoutBuild.substring(dash + 1);
    }

    private static String part(String version, int index) {
        String[] parts = core(version).split("\\.");
        return index < parts.length ? parts[index] : "0";
    }

    static int compare(String a, String b) {
        int length = Math.max(core(a).split("\\.").length, core(b).split("\\.").length);
        for (int i = 0; i < length; i++) {
            int order = compareParts(part(a, i), part(b, i));
            if (order != 0) {
                return order;
            }
        }
        String preA = preRelease(a);
        String preB = preRelease(b);
        if (preA == null || preB == null) {
            return preA == preB ? 0 : preA == null ? 1 : -1; // 1.0-beta es anterior a 1.0
        }
        String[] partsA = preA.split("\\.");
        String[] partsB = preB.split("\\.");
        for (int i = 0; i < Math.min(partsA.length, partsB.length); i++) {
            int order = compareParts(partsA[i], partsB[i]);
            if (order != 0) {
                return order;
            }
        }
        return Integer.compare(partsA.length, partsB.length);
    }

    private static int compareParts(String a, String b) {
        boolean numberA = a.matches("\\d+");
        boolean numberB = b.matches("\\d+");
        if (numberA && numberB) {
            return new BigInteger(a).compareTo(new BigInteger(b));
        }
        return numberA == numberB ? a.compareTo(b) : numberA ? -1 : 1;
    }
}
