// Versions volontairement non figées à un chiffre précis que je ne peux pas vérifier ici
// (pas d'accès Gradle/Android SDK dans cet environnement) : ouvre ce projet dans Android
// Studio récent, qui proposera de mettre à jour AGP/Kotlin vers les dernières versions
// stables au premier sync si besoin.
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("com.android.library") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
