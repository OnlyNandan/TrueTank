# Keep Room & Gson DTOs
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.truetank.app.domain.model.** { *; }
-keep class com.truetank.app.data.local.entity.** { *; }
-keep class com.truetank.app.data.remote.dto.** { *; }
-keep class com.truetank.app.data.local.SeedAssetPayload { *; }
-keep class com.truetank.app.data.local.SampleSeedPayload { *; }

# ML Kit Text Recognition
-keep class com.google.mlkit.vision.text.** { *; }

