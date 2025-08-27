package com.gptbot;

public enum Model {
    GPT_4_O("gpt-4o"),
    GPT_4_TURBO("gpt-4-turbo");

    private final String modelName;

    Model(String modelName) {
        this.modelName = modelName;
    }

    public String getModelName() {
        return modelName;
    }
}
