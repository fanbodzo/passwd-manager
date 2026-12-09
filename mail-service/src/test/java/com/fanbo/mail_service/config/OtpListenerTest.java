package com.fanbo.mail_service.config;

import com.fanbo.mail_service.service.OtpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OtpListenerTest {

    @Mock
    private OtpService otpService;

    @InjectMocks
    private OtpListener otpListener;

    @Test
    void handleUserLogin_shouldGenerateCodeForEmailFromQueue() {
        //wiadomosc z RabbitMQ (wyslana przez user-service przy logowaniu) to sam email
        otpListener.handleUserLogin("jan@test.pl");

        verify(otpService).generateCodeAndSave("jan@test.pl");
    }
}
