# Retrofit reflects on the suspend endpoint's generic signature and annotations.
# Room, Retrofit and kotlinx.serialization also supply their own consumer rules.
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keep,allowoptimization,allowobfuscation interface com.example.calorietracker.data.remote.VisionApi { *; }
