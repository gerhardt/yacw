# YACW Clock – R8 rules for the release build.

# ViewPager finds its PagerTabStrip through the runtime annotation @ViewPager.DecorView.
# Without these rules R8 strips the annotation and the tab strip disappears.
-keepattributes RuntimeVisibleAnnotations
-keep @interface androidx.viewpager.widget.ViewPager$DecorView
-keep @androidx.viewpager.widget.ViewPager$DecorView class * { *; }

# Custom preferences and fragments are instantiated from XML by reflection.
-keep class ch.gerhardt.yacw.ui.pref.** { public <init>(...); }
-keep class ch.gerhardt.yacw.ui.** extends androidx.fragment.app.Fragment { public <init>(); }
