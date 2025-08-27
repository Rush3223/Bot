package com.gptbot;

import com.theokanning.openai.completion.chat.ChatMessage;
import java.util.ArrayList;
import java.util.List;

public class UserState {

    private final List<ChatMessage> conversationHistory = new ArrayList<>();
    private Model selectedModel = Model.GPT_4_O; // Default model

    public List<ChatMessage> getConversationHistory() {
        return conversationHistory;
    }

    public void addMessage(ChatMessage message) {
        this.conversationHistory.add(message);
    }

    public Model getSelectedModel() {
        return selectedModel;
    }

    public void setSelectedModel(Model selectedModel) {
        this.selectedModel = selectedModel;
    }

    private boolean isCodingMode = false;

    public boolean isCodingMode() {
        return isCodingMode;
    }

    public void setCodingMode(boolean codingMode) {
        isCodingMode = codingMode;
    }
}
