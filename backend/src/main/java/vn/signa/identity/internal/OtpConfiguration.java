package vn.signa.identity.internal;

import java.security.SecureRandom;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class OtpConfiguration {

  @Bean
  OtpCodes otpCodes(OtpProperties properties, Environment environment) {
    String secret = properties.secret();
    if (secret == null || secret.isBlank() || secret.startsWith("change-me-")) {
      if (!environment.matchesProfiles("test")) {
        throw new IllegalStateException("Phải đặt SIGNA_OTP_SECRET");
      }
      secret = SessionTokens.newToken();
    }
    return new OtpCodes(secret, new SecureRandom());
  }

  @Bean(defaultCandidate = false)
  JavaMailSender otpMailSender(OtpProperties properties) {
    JavaMailSenderImpl sender = new JavaMailSenderImpl();
    sender.setHost(properties.smtpHost());
    sender.setPort(properties.smtpPort());
    sender.setDefaultEncoding("UTF-8");
    var smtp = sender.getJavaMailProperties();
    boolean hasUser = StringUtils.hasText(properties.smtpUsername());
    boolean hasPassword = StringUtils.hasText(properties.smtpPassword());
    if (hasUser != hasPassword || (hasUser && !properties.smtpStarttls())) {
      throw new IllegalStateException("SMTP cần cả thông tin xác thực và STARTTLS");
    }
    if (hasUser) {
      sender.setUsername(properties.smtpUsername());
      sender.setPassword(properties.smtpPassword());
      smtp.setProperty("mail.smtp.auth", "true");
    }
    if (properties.smtpStarttls()) {
      smtp.setProperty("mail.smtp.starttls.enable", "true");
      smtp.setProperty("mail.smtp.starttls.required", "true");
      smtp.setProperty("mail.smtp.ssl.checkserveridentity", "true");
    }
    smtp.setProperty("mail.smtp.connectiontimeout", "3000");
    smtp.setProperty("mail.smtp.timeout", "3000");
    smtp.setProperty("mail.smtp.writetimeout", "3000");
    return sender;
  }

  @Bean(defaultCandidate = false)
  ThreadPoolTaskExecutor passwordOtpExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(2);
    executor.setQueueCapacity(64);
    executor.setThreadNamePrefix("password-otp-");
    return executor;
  }
}
