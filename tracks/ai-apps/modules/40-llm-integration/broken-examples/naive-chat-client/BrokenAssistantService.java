package lab.aiapps.llmintegration.broken.naive;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Provides answers to support questions and summaries of support notes.
 * The returned text can be displayed directly in the support console.
 */
@Service
public class BrokenAssistantService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BrokenAssistantService.class);

    private final String apiKey = "sk-demo-key";

    @Autowired
    private ChatClient chatClient;

    public BrokenAssistantService() {
        System.out.println("Initializing support assistant with OpenAI API key " + apiKey);
    }

    /**
     * Answers a question from the support console.
     *
     * @param question the question as entered by the support agent
     * @return the assistant's answer
     */
    public String answer(String question) {
        String systemPrompt = "You are a support assistant. Respond concisely and use plain language.";
        while (true) {
            try {
                return chatClient.prompt()
                        .system(systemPrompt)
                        .user(question)
                        .call()
                        .content();
            } catch (Exception exception) {
                LOGGER.warn("Could not generate an answer. Retrying.", exception);
            }
        }
    }

    /**
     * Condenses case notes into a short summary for the next support agent.
     *
     * @param notes the accumulated notes from the support case
     * @return a handoff summary
     */
    public String summarize(String notes) {
        String systemPrompt = "You are a support assistant. Respond concisely and use plain language.";
        String userMessage = "Summarize these case notes for the next support agent:\n\n" + notes;
        ChatClient summaryClient = ChatClient.create(OpenAiChatModel.builder()
                .openAiApi(OpenAiApi.builder().apiKey(apiKey).build())
                .build());
        return summaryClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }
}
