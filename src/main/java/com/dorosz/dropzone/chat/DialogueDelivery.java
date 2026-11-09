package com.dorosz.dropzone.chat;

public record DialogueDelivery(boolean chat, boolean bubble) {
    public static DialogueDelivery of(boolean bubbleOnly, boolean bubbleAvailable) {
        return new DialogueDelivery(!bubbleOnly, bubbleAvailable);
    }

    public boolean isSilent() {
        return !this.chat && !this.bubble;
    }
}
