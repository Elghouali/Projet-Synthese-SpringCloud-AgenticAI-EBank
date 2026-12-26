package ma.enset.synthese.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

/**
 *
 * @author Yousef ELHAID
 */
class AssistantInstructionsTest {

    @Test
    void assistantIsToldThatAmountsAreInMad() {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("config-repo/chatbot-service.yml"));

        assertThat(yaml.getObject().getProperty("app.chatbot.system-instructions"))
            .contains("All amounts are in Moroccan dirhams (MAD)");
    }
}
