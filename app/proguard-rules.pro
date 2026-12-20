# Loaded by class name from the Google Cast framework manifest metadata.
-keep class androidx.media3.cast.DefaultCastOptionsProvider {
    public <init>();
}

# Jaudiotagger uses reflection to instantiate ID3 frame-body implementations.
# Keep these concrete classes, their names, and their constructors/members;
# preserving the whole library would also retain desktop-only test classes.
-keep class org.jaudiotagger.tag.id3.framebody.** {
    *;
}

# Jaudiotagger derives package information at runtime for ID3 frame handling.
-keeppackagenames org.jaudiotagger.**

# Jaudiotagger includes optional desktop-Java image and test/logging paths.
# Android does not provide these APIs; Clix uses AndroidArtwork instead.
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.swing.**
-dontwarn sun.security.action.**
