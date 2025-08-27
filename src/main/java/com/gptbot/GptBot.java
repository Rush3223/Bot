package com.gptbot;

import com.theokanning.openai.completion.chat.ChatContent;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.completion.chat.ChatMessageRole;
import com.theokanning.openai.completion.chat.ImageUrl;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.ActionType;
import org.telegram.telegrambots.meta.api.methods.GetFile;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.File;
import org.telegram.telegrambots.meta.api.objects.PhotoSize;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.InputStream;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GptBot extends TelegramLongPollingBot {

    private final GptApiService gptApiService = new GptApiService();
    private final ConversationPersistenceService persistenceService = new ConversationPersistenceService();
    private final Map<Long, UserState> userStateMap;

    // Config
    private static final int HISTORY_TRUNCATION_LIMIT = 20;

    // Command constants
    private static final String START_COMMAND = "/start";
    private static final String HELP_COMMAND = "/help";
    private static final String MODEL_COMMAND = "/model";
    private static final String CODE_COMMAND = "/code";
    private static final String ENDCODE_COMMAND = "/endcode";

    // System prompts
    private static final ChatMessage GENERAL_SYSTEM_PROMPT = new ChatMessage(ChatMessageRole.SYSTEM.value(), "You are a helpful assistant. Format your responses using MarkdownV2 where appropriate.");
    private static final ChatMessage CODING_SYSTEM_PROMPT = new ChatMessage(ChatMessageRole.SYSTEM.value(), "You are an expert programming assistant. Provide clear, efficient, and well-explained code solutions. Format your code snippets appropriately using MarkdownV2.");

    // Help message
    private static final String HELP_TEXT = "Welcome to the GPT Bot\\! Here's what I can do:\n\n" +
            "*/model* \\- Choose your preferred GPT model \\(GPT\\-4o or GPT\\-4 Turbo\\)\\.\n" +
            "*/code* \\- Switch to a special mode for programming questions\\.\n" +
            "*/endcode* \\- Return to normal conversation mode\\.\n" +
            "*Send a photo* \\- I will analyze the image and tell you what I see\\.\n\n" +
            "Just type your message to start a conversation\\!";

    public GptBot() {
        super();
        this.userStateMap = persistenceService.loadConversations();
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasMessage() && update.getMessage().hasPhoto()) {
            handlePhotoMessage(update);
        } else if (update.hasMessage() && update.getMessage().hasText()) {
            handleTextMessage(update);
        } else if (update.hasCallbackQuery()) {
            handleCallbackQuery(update);
        }
    }

    private void handlePhotoMessage(Update update) {
        long chatId = update.getMessage().getChatId();
        sendTypingAction(chatId);
        UserState userState = userStateMap.computeIfAbsent(chatId, k -> new UserState());

        List<PhotoSize> photos = update.getMessage().getPhoto();
        PhotoSize largestPhoto = photos.stream()
                .max(Comparator.comparing(PhotoSize::getFileSize))
                .orElse(null);

        if (largestPhoto == null) {
            sendTextMessage(chatId, "Could not find photo to process.");
            return;
        }

        try {
            String base64Image = downloadAndEncodeImage(largestPhoto.getFileId());
            String caption = update.getMessage().getCaption() != null ? update.getMessage().getCaption() : "What's in this image?";

            List<ChatContent> content = new ArrayList<>();
            content.add(new ChatContent(caption));
            content.add(new ChatContent(new ImageUrl("data:image/jpeg;base64," + base64Image)));

            ChatMessage visionMessage = new ChatMessage(ChatMessageRole.USER.value(), content);

            List<ChatMessage> apiHistory = new ArrayList<>();
            apiHistory.add(GENERAL_SYSTEM_PROMPT);
            apiHistory.add(visionMessage);

            String botResponseText = gptApiService.getChatResponse(apiHistory, userState.getSelectedModel());

            userState.addMessage(new ChatMessage(ChatMessageRole.USER.value(), caption));
            userState.addMessage(new ChatMessage(ChatMessageRole.ASSISTANT.value(), botResponseText));
            persistenceService.saveConversations(userStateMap);

            sendTextMessage(chatId, botResponseText);

        } catch (Exception e) {
            e.printStackTrace();
            sendTextMessage(chatId, "Sorry, an error occurred while processing the image.");
        }
    }

    private String downloadAndEncodeImage(String fileId) throws TelegramApiException {
        GetFile getFile = new GetFile();
        getFile.setFileId(fileId);
        File file = execute(getFile);
        String fileUrl = file.getFileUrl(getBotToken());

        try (InputStream in = new URL(fileUrl).openStream()) {
            byte[] fileContent = in.readAllBytes();
            return Base64.getEncoder().encodeToString(fileContent);
        } catch (Exception e) {
            throw new RuntimeException("Failed to download or encode image", e);
        }
    }

    private void handleTextMessage(Update update) {
        long chatId = update.getMessage().getChatId();
        String messageText = update.getMessage().getText();
        UserState userState = userStateMap.computeIfAbsent(chatId, k -> new UserState());

        if (START_COMMAND.equals(messageText) || HELP_COMMAND.equals(messageText)) {
            sendTextMessage(chatId, HELP_TEXT);
            return;
        } else if (MODEL_COMMAND.equals(messageText)) {
            sendModelSelectionKeyboard(chatId);
            return;
        } else if (CODE_COMMAND.equals(messageText)) {
            userState.setCodingMode(true);
            persistenceService.saveConversations(userStateMap);
            sendTextMessage(chatId, "✅ Switched to Coding Mode. I will now assist with programming tasks.");
            return;
        } else if (ENDCODE_COMMAND.equals(messageText)) {
            userState.setCodingMode(false);
            persistenceService.saveConversations(userStateMap);
            sendTextMessage(chatId, "✅ Switched back to normal chat mode.");
            return;
        }

        sendTypingAction(chatId);
        userState.addMessage(new ChatMessage(ChatMessageRole.USER.value(), messageText));

        List<ChatMessage> fullHistory = userState.getConversationHistory();
        int historySize = fullHistory.size();
        List<ChatMessage> truncatedHistory = historySize > HISTORY_TRUNCATION_LIMIT
                ? fullHistory.subList(historySize - HISTORY_TRUNCATION_LIMIT, historySize)
                : fullHistory;

        List<ChatMessage> apiHistory = new ArrayList<>();
        if (userState.isCodingMode()) {
            apiHistory.add(CODING_SYSTEM_PROMPT);
        } else {
            apiHistory.add(GENERAL_SYSTEM_PROMPT);
        }
        apiHistory.addAll(truncatedHistory);

        String botResponseText = gptApiService.getChatResponse(apiHistory, userState.getSelectedModel());
        userState.addMessage(new ChatMessage(ChatMessageRole.ASSISTANT.value(), botResponseText));
        persistenceService.saveConversations(userStateMap);

        sendTextMessage(chatId, botResponseText);
    }

    private void handleCallbackQuery(Update update) {
        long chatId = update.getCallbackQuery().getMessage().getChatId();
        String data = update.getCallbackQuery().getData();

        UserState userState = userStateMap.computeIfAbsent(chatId, k -> new UserState());

        try {
            Model selectedModel = Model.valueOf(data);
            userState.setSelectedModel(selectedModel);
            persistenceService.saveConversations(userStateMap);

            String confirmationText = "Model updated to: " + selectedModel.name();
            EditMessageText newTxt = EditMessageText.builder()
                .chatId(String.valueOf(chatId))
                .messageId(update.getCallbackQuery().getMessage().getMessageId())
                .text(confirmationText)
                .build();
            execute(newTxt);

        } catch (IllegalArgumentException | TelegramApiException e) {
            e.printStackTrace();
            sendTextMessage(chatId, "Failed to update model.");
        }
    }

    private void sendModelSelectionKeyboard(long chatId) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText("Please choose a GPT model:");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        List<InlineKeyboardButton> row = new ArrayList<>();

        for (Model model : Model.values()) {
            InlineKeyboardButton button = new InlineKeyboardButton();
            button.setText(model.name());
            button.setCallbackData(model.name());
            row.add(button);
        }

        rows.add(row);
        markup.setKeyboard(rows);
        message.setReplyMarkup(markup);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendTypingAction(long chatId) {
        SendChatAction chatAction = new SendChatAction();
        chatAction.setChatId(String.valueOf(chatId));
        chatAction.setAction(ActionType.TYPING);
        try {
            execute(chatAction);
        } catch (TelegramApiException e) {
            e.printStackTrace();
        }
    }

    private void sendTextMessage(long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(text);
        message.setParseMode("MarkdownV2");
        try {
            execute(message);
        } catch (TelegramApiException e) {
            // If MarkdownV2 parsing fails, try sending as plain text
            e.printStackTrace();
            message.setParseMode(null);
            try {
                execute(message);
            } catch (TelegramApiException ex) {
                ex.printStackTrace();
            }
        }
    }

    @Override
    public String getBotUsername() {
        return ConfigLoader.getProperty("bot.username");
    }

    @Override
    public String getBotToken() {
        return ConfigLoader.getProperty("bot.token");
    }
}
