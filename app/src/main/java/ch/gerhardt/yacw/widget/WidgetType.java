package ch.gerhardt.yacw.widget;

import ch.gerhardt.yacw.R;

public enum WidgetType {
    SMALL(R.string.previewWidgetSmall, SmallWidget.class),
    WIDE(R.string.previewWidgetWide, WideWidget.class),
    BIG(R.string.previewWidgetBig, BigWidget.class),
    TALL(R.string.previewWidgetTall, TallWidget.class),
    FORECAST(R.string.previewWidgetForecast, ForecastWidget.class);

    public final int label;
    public final Class<?> provider;

    WidgetType(int label, Class<?> provider) {
        this.label = label;
        this.provider = provider;
    }

    /** Preview size in dp (width, height) used inside the app. */
    public int[] previewDp() {
        switch (this) {
            case WIDE: return new int[]{340, 96};
            case BIG: return new int[]{340, 230};
            case TALL: return new int[]{180, 250};
            case FORECAST: return new int[]{350, 180};
            default: return new int[]{200, 160};
        }
    }

    public static WidgetType forProvider(String className) {
        for (WidgetType t : values()) if (t.provider.getName().equals(className)) return t;
        return SMALL;
    }
}
