plugins {
    id("lab.java-conventions")
}

dependencies {
    implementation(libs.spring.tx)
    implementation(libs.spring.jdbc)
    implementation(libs.spring.context)
    implementation(libs.hikari.cp)
    implementation(libs.jakarta.annotation.api)
    implementation(libs.aspectjweaver)
    testImplementation(libs.spring.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)

    // The PostgreSQL isolation harness lives in the examples source set so the docs can embed it;
    // the integration test runs it against a real PostgreSQL container to prove the documented
    // outcomes instead of predicting them.
    integrationTestImplementation(sourceSets["examples"].output)
    integrationTestImplementation(project(":modules:test-support"))
    integrationTestRuntimeOnly(libs.postgresql)
    integrationTestImplementation(libs.awaitility)
}
