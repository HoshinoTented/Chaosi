plugins {
  kotlin("jvm") version "2.4.0"
  id("antlr")
}

group = "com.github.hoshinotented"
version = "1.0-SNAPSHOT"

repositories {
  mavenCentral()
}

val kalaVersion = "0.82.0"

dependencies {
  implementation("org.glavo.kala:kala-common:$kalaVersion")
  implementation("org.glavo.kala:kala-collection:$kalaVersion")
  implementation("org.aya-prover:pretty:0.40.0")
  antlr("org.antlr:antlr4:4.13.2")
  
  testImplementation(kotlin("test"))
}

kotlin {
  jvmToolchain(25)
}

tasks.test {
  useJUnitPlatform()
}