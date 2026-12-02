plugins {
    id("lab.java-conventions")
}

dependencies {
    implementation(libs.jakarta.persistence.api)
    implementation(libs.hibernate.core)
    implementation(libs.spring.data.jpa)
    // Required by Spring Data JPA auditing (@EnableJpaAuditing); spring-boot-starter-data-jpa ships it.
    implementation(libs.spring.aspects)
    implementation(libs.spring.context)
    implementation(libs.spring.tx)
    implementation(libs.spring.jdbc)
    implementation(libs.spring.web)
    implementation(libs.jackson.databind)
    implementation(libs.jakarta.annotation.api)
    // Bounded, jittered retries of optimistic-lock conflicts (locking package).
    implementation(libs.resilience4j.retry)
    testImplementation(libs.spring.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)

    // Fetch-plan SQL counts depend on the real Hibernate + PostgreSQL behavior, not mocks.
    integrationTestImplementation(project(":modules:test-support"))
    integrationTestRuntimeOnly(libs.postgresql)
    // Open-in-view runs the real OpenEntityManagerInViewInterceptor around a mock servlet request
    // and reads Hikari's active-connection count to show how long a connection stays borrowed.
    integrationTestImplementation(libs.jakarta.servlet.api)
    integrationTestImplementation(libs.hikari.cp)
    integrationTestImplementation(libs.awaitility)
}
