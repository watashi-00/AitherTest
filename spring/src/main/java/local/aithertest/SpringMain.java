package local.aithertest;

import io.aither.sdk.chat.ChatMessage;
import io.aither.sdk.client.AitherClient;
import java.util.List;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

// Minimal Spring wiring check. Configure aither.* in application.properties
// for a real provider, or point it at the standalone service.
@SpringBootApplication
public class SpringMain {
    public static void main(String[] args) {
        try (ConfigurableApplicationContext context =
                SpringApplication.run(SpringMain.class, args)) {
            AitherClient client = context.getBean(AitherClient.class);
            System.out.println(client.chat(
                List.of(ChatMessage.user("Say hello in one word.")))
                .message().content());
        }
    }
}
