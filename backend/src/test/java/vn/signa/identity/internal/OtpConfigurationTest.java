package vn.signa.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class OtpConfigurationTest {

  private final WebApplicationContextRunner context =
      new WebApplicationContextRunner()
          .withUserConfiguration(OtpConfiguration.class, PropertiesConfiguration.class);

  @Test
  void webContextFailsWithoutSecretOutsideTest() {
    context
        .withPropertyValues("spring.profiles.active=local")
        .run(application ->
            assertThat(application.getStartupFailure())
                .hasStackTraceContaining("Phải đặt SIGNA_OTP_SECRET"));
  }

  @Test
  void testProfileGeneratesSecretWhenMissing() {
    context
        .withPropertyValues("spring.profiles.default=test")
        .run(application -> {
          assertThat(application).hasSingleBean(OtpCodes.class);
          assertThat(application.getBean(OtpCodes.class).generate()).matches("[0-9]{6}");
        });
  }

  @Test
  void configuresSmtpFromIdentityProperties() {
    context
        .withPropertyValues(
            "signa.identity.otp.secret=test-key",
            "signa.identity.otp.smtp-host=mailpit",
            "signa.identity.otp.smtp-port=2025")
        .run(application -> {
          assertThat(application).hasSingleBean(OtpCodes.class);
          JavaMailSenderImpl sender = (JavaMailSenderImpl) application.getBean("otpMailSender");
          assertThat(sender.getHost()).isEqualTo("mailpit");
          assertThat(sender.getPort()).isEqualTo(2025);
          assertThat(sender.getDefaultEncoding()).isEqualTo("UTF-8");
        });
  }

  @Test
  void requiresAuthenticatedSmtpToUseStarttls() {
    context
        .withPropertyValues(
            "signa.identity.otp.secret=test-key",
            "signa.identity.otp.smtp-username=test@example.invalid",
            "signa.identity.otp.smtp-password=test-fixture")
        .run(application ->
            assertThat(application.getStartupFailure())
                .hasStackTraceContaining("SMTP cần cả thông tin xác thực và STARTTLS"));
  }

  @Test
  void configuresAuthenticatedSmtpWithRequiredStarttlsAndIdentityCheck() {
    context
        .withPropertyValues(
            "signa.identity.otp.secret=test-key",
            "signa.identity.otp.smtp-host=smtp.example.invalid",
            "signa.identity.otp.smtp-port=587",
            "signa.identity.otp.smtp-username=test@example.invalid",
            "signa.identity.otp.smtp-password=test-fixture",
            "signa.identity.otp.smtp-starttls=true")
        .run(application -> {
          JavaMailSenderImpl sender = (JavaMailSenderImpl) application.getBean("otpMailSender");
          assertThat(sender.getPort()).isEqualTo(587);
          assertThat(sender.getUsername()).isEqualTo("test@example.invalid");
          assertThat(sender.getJavaMailProperties())
              .containsEntry("mail.smtp.auth", "true")
              .containsEntry("mail.smtp.starttls.required", "true")
              .containsEntry("mail.smtp.ssl.checkserveridentity", "true");
        });
  }

  @TestConfiguration(proxyBeanMethods = false)
  @EnableConfigurationProperties(OtpProperties.class)
  static class PropertiesConfiguration {}
}
