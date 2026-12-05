# Regras de ProGuard / R8 para Meraki Finance

-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,InnerClasses,Signature

# Componentes declarados no AndroidManifest.xml
-keep class com.meraki.financas.MerakiApplication { *; }
-keep class com.meraki.financas.MainActivity { *; }
-keep class com.meraki.financas.service.MerakiNotificationListener { *; }

# Enums de domínio serializados por nome (Room e Backup JSON)
-keep enum com.meraki.financas.domain.model.** { *; }

# Kotlinx Serialization (Backup JSON e rotas tipadas do Navigation Compose)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.meraki.financas.data.backup.**$$serializer { *; }
-keepclassmembers class com.meraki.financas.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.meraki.financas.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.meraki.financas.ui.navigation.**$$serializer { *; }
-keepclassmembers class com.meraki.financas.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.meraki.financas.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room (SQLite)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class com.meraki.financas.data.local.MerakiTypeConverters { *; }
-dontwarn androidx.room.paging.**

# Koin (Injeção de Dependência)
-keep class org.koin.** { *; }
-keep class com.meraki.financas.di.** { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}

# Jetpack Glance (AppWidgets)
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class com.meraki.financas.ui.widget.** { *; }

# AppCompat per-app locales metadata service
-keep class androidx.appcompat.app.AppLocalesMetadataHolderService { *; }
