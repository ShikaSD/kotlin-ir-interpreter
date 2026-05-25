plugins {
    id("me.champeau.jmh") version "0.6.6"
    kotlin("jvm")
}

configurations {
    getByName("implementation")?.extendsFrom(getByName("jmh"))
}

dependencies {
    jmh(kotlin("stdlib"))
}

jmh {
    fork.set(1)
    warmupIterations.set(2)
}
