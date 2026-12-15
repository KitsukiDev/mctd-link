plugins {
    `java-library`
}

dependencies {
    api("com.fasterxml.jackson.core:jackson-databind:2.16.0")
    api("org.mongodb:mongodb-driver-sync:4.11.1")
    api("org.redisson:redisson:3.25.0")
    api("net.dv8tion:JDA:5.0.0-beta.18") {
        exclude(module = "opus-java")
    }
}

base {
    archivesName.set("mctdlink-common")
}
