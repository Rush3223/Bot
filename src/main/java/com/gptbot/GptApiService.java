package com.gptbot;

import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.service.OpenAiService;

import java.time.Duration;
import java.util.List;

public class GptApiService {

    private final OpenAiService service;

    public GptApiService() {
        String token = ConfigLoader.getProperty("openai.token");
        this.service = new OpenAiService(token, Duration.ofSeconds(30));
    }

    public String getChatResponse(List<ChatMessage> history, Model model) {
        try {
            ChatCompletionRequest completionRequest = ChatCompletionRequest.builder()
                    .model(model.getModelName())
                    .messages(history)
                    .n(1)
                    .maxTokens(1500) // A reasonable default for both text and vision
                    .build();

            ChatMessage responseMessage = service.createChatCompletion(completionRequest).getChoices().get(0).getMessage();
            return responseMessage.getContent();
        } catch (Exception e) {
            e.printStackTrace();
            // Generic error message works for both cases
            return "Sorry, an error occurred while processing your request.";
        }
    }
}
