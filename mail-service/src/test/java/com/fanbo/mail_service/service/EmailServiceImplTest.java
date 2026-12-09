package com.fanbo.mail_service.service;

import com.fanbo.mail_service.entity.EmailDetails;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private EmailServiceImpl emailService;

    @Test
    void sendEmail_shouldSendMessageToRecipient() {
        String result = emailService.sendEmail(new EmailDetails("jan@test.pl", "Login Code", "Your login code:123456"));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("jan@test.pl");
        assertThat(captor.getValue().getSubject()).isEqualTo("Login Code");
        assertThat(captor.getValue().getText()).contains("123456");
        assertThat(result).isEqualTo("Mail sent successfully");
    }

    @Test
    void sendEmail_shouldNotThrow_whenSmtpIsDown() {
        doThrow(new MailSendException("SMTP nie odpowiada")).when(mailSender).send(any(SimpleMailMessage.class));

        String result = emailService.sendEmail(new EmailDetails("jan@test.pl", "Login Code", "kod"));

        assertThat(result).isEqualTo("Error sending email");
    }
}
