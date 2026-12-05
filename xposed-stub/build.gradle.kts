// Compile-only stand-ins for the Xposed API (de.robv.android.xposed, API 82).
// LSPosed provides the real classes at runtime; nothing from this module is packaged.
plugins { `java-library` }

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
