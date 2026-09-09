package com.dorosz.dropzone.chat;

import java.util.List;
import java.util.Optional;

public enum ChatCommand {
    FOLLOW(List.of("follow")),
    GO_HOME(List.of("home")),
    STANCE_PASSIVE(List.of("passive", "peaceful")),
    STANCE_DEFENSIVE(List.of("defensive", "defend")),
    STANCE_REACTIVE(List.of("reactive", "neutral")),
    STANCE_AGGRESSIVE(List.of("aggressive", "attack"));

    private final List<String> keywords;

    ChatCommand(List<String> keywords) {
        this.keywords = keywords;
    }

    public static Optional<ChatCommand> match(List<String> words) {
        for (ChatCommand command : values()) {
            for (String word : words) {
                for (String keyword : command.keywords) {
                    if (FuzzyMatch.matches(word, keyword)) {
                        return Optional.of(command);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
