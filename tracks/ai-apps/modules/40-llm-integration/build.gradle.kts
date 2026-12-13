plugins {
    id("lab.aiapps-conventions")
}

dependencies {
    implementation(platform(libs.spring.ai.bom))
    implementation(platform(libs.langchain4j.bom))

    implementation(libs.spring.context)
    implementation(libs.jakarta.annotation.api)
    implementation(libs.jackson.databind)

    implementation(libs.spring.ai.openai)
    implementation(libs.spring.ai.client.chat)
    implementation(libs.langchain4j)
    implementation(libs.langchain4j.open.ai)

    testImplementation(libs.spring.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(project(":test-support"))
}
