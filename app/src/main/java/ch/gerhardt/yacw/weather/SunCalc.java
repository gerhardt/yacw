package ch.gerhardt.yacw.weather;

/** NOAA sunrise/sunset approximation (accuracy about one minute), used where a provider does not supply it. */
public final class SunCalc {
    private SunCalc() {}

    /** @return {sunrise, sunset} in epoch ms for the UTC day containing {@code timeMs}; 0 for polar day/night. */
    public static long[] sunriseSunset(long timeMs, double lat, double lon) {
        double jd = timeMs / 86400000.0 + 2440587.5;
        double n = Math.floor(jd - 2451545.0 + 0.0008);
        double jStar = n - lon / 360.0;
        double m = (357.5291 + 0.98560028 * jStar) % 360;
        double mr = Math.toRadians(m);
        double cEq = 1.9148 * Math.sin(mr) + 0.02 * Math.sin(2 * mr) + 0.0003 * Math.sin(3 * mr);
        double lambda = Math.toRadians((m + cEq + 180 + 102.9372) % 360);
        double jTransit = 2451545.0 + jStar + 0.0053 * Math.sin(mr) - 0.0069 * Math.sin(2 * lambda);
        double decl = Math.asin(Math.sin(lambda) * Math.sin(Math.toRadians(23.44)));
        double latR = Math.toRadians(lat);
        double cosW = (Math.sin(Math.toRadians(-0.833)) - Math.sin(latR) * Math.sin(decl)) / (Math.cos(latR) * Math.cos(decl));
        if (cosW < -1 || cosW > 1) return new long[]{0, 0};
        double w0 = Math.toDegrees(Math.acos(cosW));
        double rise = jTransit - w0 / 360.0, set = jTransit + w0 / 360.0;
        return new long[]{(long) ((rise - 2440587.5) * 86400000.0), (long) ((set - 2440587.5) * 86400000.0)};
    }
}
