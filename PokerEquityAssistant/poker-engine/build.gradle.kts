plugins {
    kotlin("jvm")
    application
}

repositories { mavenCentral() }

dependencies {
    testImplementation(kotlin("test"))
}

kotlin { jvmToolchain(17) }

application {
    mainClass.set("com.pokerassistant.engine.DemoKt")
}

tasks.test { useJUnitPlatform() }
