// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.spotless)
}

spotless {
    lineEndings = com.diffplug.spotless.LineEnding.UNIX
    java {
        target("app/src/**/*.java")
        googleJavaFormat("1.25.2")
    }
}