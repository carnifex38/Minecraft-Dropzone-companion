package com.dorosz.dropzone.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

class PersonalityRosterLifetimeTest {
    private static final Path CLIENT = Path.of("src/main/java/com/dorosz/dropzone/client/DropzoneClient.java");
    private static final Pattern METHOD = Pattern.compile("(?ms)^    (?:private )?static void (\\w+)\\([^)]*\\) \\{\\n(.*?)^    \\}");

    @Test
    void thePersonalityListIsForgottenInOnePlace() throws IOException {
        assertEquals(List.of("clearConnectionState"), methodsCalling("PersonalityRosterSink.clear();"));
    }

    @Test
    void onlyJoiningAndLeavingReachThatPlaceBecauseTheServerSendsTheListOnJoin() throws IOException {
        assertEquals(List.of("onClientLoggingIn", "onClientLoggingOut"), methodsCalling("clearConnectionState();"));
    }

    private static List<String> methodsCalling(String call) throws IOException {
        String source = Files.readString(CLIENT, StandardCharsets.UTF_8).replace("\r\n", "\n");
        List<String> callers = new ArrayList<>();
        Matcher method = METHOD.matcher(source);
        while (method.find()) {
            if (method.group(2).contains(call)) {
                callers.add(method.group(1));
            }
        }
        return callers;
    }
}
