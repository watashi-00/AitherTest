import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.chat.ChatStreamEvent;
import io.aither.sdk.runtime.AitherRuntime;
import io.aither.sdk.runtime.ChatStream;
import io.aither.sdk.testing.FakeProvider;
import java.util.List;

public class StreamingTest {
    public static void main(String[] args) {
        try (AitherRuntime runtime = AitherRuntime.builder()
                .chatProvider(FakeProvider.chat(List.of(
                    FakeProvider.stream("1", "\n\n", "2", "\n\n", "3"))))
                .build()
                .start()) {
            StringBuilder joined = new StringBuilder();
            try (ChatStream stream = runtime.chatStream(
                    List.of(ChatMessage.user("Count")))) {
                while (stream.hasNext()) {
                    ChatStreamEvent event = stream.next();
                    System.out.println("event=" + event.type()
                        + " content=[" + event.content() + "]");
                    if ("delta".equals(event.type())) {
                        joined.append(event.content());
                    }
                }
            }
            if (!"1\n\n2\n\n3".equals(joined.toString())) {
                throw new IllegalStateException("unexpected joined deltas");
            }
            System.out.println("PASS StreamingTest");
        }
    }
}
