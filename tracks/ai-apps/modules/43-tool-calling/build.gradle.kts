plugins {
    id("lab.aiapps-conventions")
}

dependencies {
    implementation(platform(libs.spring.ai.bom))
    implementation(platform(libs.langchain4j.bom))

    implementation(libs.spring.context)
    implementation(libs.jakarta.annotation.api)
    implementation(libs.jackson.databind)

    // Tool calling rides on the existing LlmPort: the model emits a JSON tool request.
    implementation(project(":modules:40-llm-integration"))

    testImplementation(libs.spring.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(project(":test-support"))
}
