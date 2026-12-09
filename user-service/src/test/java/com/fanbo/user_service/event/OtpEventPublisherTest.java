package com.fanbo.user_service.event;

import com.fanbo.user_service.config.RabbitMQConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OtpEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OtpEventPublisher otpEventPublisher;

    @Test
    void publishOtpEvent_shouldSendEmailToOtpExchangeWithRoutingKey() {
        otpEventPublisher.publishOtpEvent("jan@test.pl");

        verify(rabbitTemplate).convertAndSend("User_Mail", "otp.send", "jan@test.pl");
    }

    @Test
    void rabbitConfig_shouldBindDurableQueueToExchange() {
        //te same nazwy musza byc w mail-service, inaczej kod OTP nigdy nie dojdzie
        RabbitMQConfig config = new RabbitMQConfig();
        Binding binding = config.binding(config.topicExchange(), config.queue());

        assertThat(config.queue().getName()).isEqualTo("OTP_user");
        assertThat(config.queue().isDurable()).isTrue();
        assertThat(binding.getExchange()).isEqualTo("User_Mail");
        assertThat(binding.getRoutingKey()).isEqualTo("otp.send");
    }
}
