package com.gptbot;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConversationPersistenceService {

    private static final String FILE_PATH = "conversations.json";
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final Type mapType = new TypeToken<ConcurrentHashMap<Long, UserState>>() {}.getType();

    public void saveConversations(Map<Long, UserState> userStateMap) {
        try (FileWriter writer = new FileWriter(FILE_PATH)) {
            gson.toJson(userStateMap, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public Map<Long, UserState> loadConversations() {
        try (FileReader reader = new FileReader(FILE_PATH)) {
            Map<Long, UserState> loadedMap = gson.fromJson(reader, mapType);
            if (loadedMap != null) {
                return new ConcurrentHashMap<>(loadedMap);
            }
        } catch (IOException e) {
            // File not found is expected on first run
            System.out.println("No existing conversation file found. Starting fresh.");
        }
        return new ConcurrentHashMap<>();
    }
}
