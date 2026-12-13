plugins {
    id("lab.aiapps-conventions")
}

dependencies {
    implementation(platform(libs.spring.ai.bom))
    implementation(platform(libs.langchain4j.bom))

    implementation(libs.spring.context)
    implementation(libs.jakarta.annotation.api)
    implementation(libs.jackson.databind)

    // RAG composes the two ports: retrieval + generation.
    implementation(project(":modules:40-llm-integration"))
    implementation(project(":modules:41-embeddings"))

    testImplementation(libs.spring.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(project(":test-support"))
}
