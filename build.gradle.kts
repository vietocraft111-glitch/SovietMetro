plugins {
    java
}
group = "ru.sovietmetro"
version = "3.0.0"
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}
dependencies {
    compileOnly("io.papermc.paper:paper-api:26.1.2.build.62-stable")
}
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}
