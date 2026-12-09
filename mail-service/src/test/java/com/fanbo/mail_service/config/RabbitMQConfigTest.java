package com.fanbo.mail_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;

import static org.assertj.core.api.Assertions.assertThat;

class RabbitMQConfigTest {

    private final RabbitMQConfig config = new RabbitMQConfig();

    @Test
    void queue_shouldBeDurable_andBoundToUserMailExchange() {
        //te same nazwy co w user-service (OtpEventPublisher), inaczej kod OTP nigdy nie dojdzie
        Binding binding = config.binding(config.topicExchange(), config.queue());

        assertThat(config.queue().getName()).isEqualTo("OTP_user");
        assertThat(config.queue().isDurable()).isTrue();
        assertThat(config.topicExchange().getName()).isEqualTo("User_Mail");
        assertThat(binding.getRoutingKey()).isEqualTo("otp.send");
    }
}
