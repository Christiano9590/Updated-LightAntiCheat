package me.vekster.lightanticheat.version.identifier;

import org.bukkit.Bukkit;

import java.lang.reflect.Method;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VerIdentifier {

    private static final Pattern LEGACY_VERSION_PATTERN = Pattern.compile("v1_(\\d+)");
    private static final Pattern MODERN_VERSION_PATTERN = Pattern.compile("(\\d+)\\.(\\d+)");
    private static final Pattern EXACT_VERSION_PATTERN = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
    private static LACVersion serverVersion = null;
    private static int[] serverVersionParts = null;

    public static LACVersion getVersion() {
        if (serverVersion != null)
            return serverVersion;

        serverVersion = parseVersion(resolveServerVersion());
        return serverVersion;
    }

    private static String resolveServerVersion() {
        try {
            Method getMinecraftVersion = Bukkit.getServer().getClass().getMethod("getMinecraftVersion");
            Object version = getMinecraftVersion.invoke(Bukkit.getServer());
            if (version instanceof String && !((String) version).isEmpty())
                return (String) version;
        } catch (ReflectiveOperationException ignored) {
        }

        String name = Bukkit.getServer().getClass().getPackage().getName();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static LACVersion parseVersion(String version) {
        Matcher legacyMatcher = LEGACY_VERSION_PATTERN.matcher(version);
        if (legacyMatcher.find())
            return fromMinorVersion(Integer.parseInt(legacyMatcher.group(1)));

        Matcher modernMatcher = MODERN_VERSION_PATTERN.matcher(version);
        if (modernMatcher.find()) {
            int majorVersion = Integer.parseInt(modernMatcher.group(1));
            int minorVersion = Integer.parseInt(modernMatcher.group(2));
            // Legacy scheme is "1.<minor>" (e.g. 1.21.11). Starting in 2026, Minecraft switched to a
            // year-based scheme where the first number is the two-digit year (26.1, 26.2, 26.3, 26.4, ...).
            // For the legacy scheme the minor number selects the handler; for the year-based scheme the
            // major (year) number does, which fromMinorVersion() maps to the newest supported handler.
            return fromMinorVersion(majorVersion == 1 ? minorVersion : majorVersion);
        }

        return LACVersion.V1_21;
    }

    public static boolean isVersionAtLeast(int major, int minor, int patch) {
        int[] versionParts = getVersionParts();
        if (versionParts[0] != major)
            return versionParts[0] > major;
        if (versionParts[1] != minor)
            return versionParts[1] > minor;
        return versionParts[2] >= patch;
    }

    private static int[] getVersionParts() {
        if (serverVersionParts != null)
            return serverVersionParts;

        String version = resolveServerVersion();
        Matcher exactMatcher = EXACT_VERSION_PATTERN.matcher(version);
        if (exactMatcher.find()) {
            serverVersionParts = new int[]{
                    Integer.parseInt(exactMatcher.group(1)),
                    Integer.parseInt(exactMatcher.group(2)),
                    exactMatcher.group(3) == null ? 0 : Integer.parseInt(exactMatcher.group(3))
            };
            return serverVersionParts;
        }

        Matcher legacyMatcher = LEGACY_VERSION_PATTERN.matcher(version);
        if (legacyMatcher.find()) {
            serverVersionParts = new int[]{1, Integer.parseInt(legacyMatcher.group(1)), 0};
            return serverVersionParts;
        }

        LACVersion lacVersion = getVersion();
        String[] fallbackParts = lacVersion.name().substring(1).split("_");
        serverVersionParts = new int[]{
                Integer.parseInt(fallbackParts[0]),
                Integer.parseInt(fallbackParts[1]),
                0
        };
        return serverVersionParts;
    }

    private static LACVersion fromMinorVersion(int minorVersion) {
        switch (minorVersion) {
            case 8:
                return LACVersion.V1_8;
            case 9:
                return LACVersion.V1_9;
            case 10:
                return LACVersion.V1_10;
            case 11:
                return LACVersion.V1_11;
            case 12:
                return LACVersion.V1_12;
            case 13:
                return LACVersion.V1_13;
            case 14:
                return LACVersion.V1_14;
            case 15:
                return LACVersion.V1_15;
            case 16:
                return LACVersion.V1_16;
            case 17:
                return LACVersion.V1_17;
            case 18:
                return LACVersion.V1_18;
            case 19:
                return LACVersion.V1_19;
            case 20:
                return LACVersion.V1_20;
            default:
                return minorVersion >= 21 ? LACVersion.V1_21 : LACVersion.V1_20;
        }
    }

}
