package com.pe.pivot.yanki.application.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pe.pivot.yanki.domain.exception.BusinessRuleException;
import com.pe.pivot.yanki.domain.model.YankiDocumentType;
import com.pe.pivot.yanki.domain.model.YankiWallet;
import com.pe.pivot.yanki.domain.model.YankiWalletStatus;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit test suite for YankiWalletDomainInitializer.
 */
class YankiWalletDomainInitializerTest {

  private YankiWalletDomainInitializer initializer;

  @BeforeEach
  void setUp() {
    initializer = new YankiWalletDomainInitializer();
  }

  @Test
  @DisplayName("Should initialize a wallet with trimmed fields and defaults (happy path)")
  void shouldBeInitializeWalletWithDefaults() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.DNI)
            .documentNumber("  12345678  ")
            .phoneNumber("  999111222  ")
            .email("  JOHN@MAIL.COM  ")
            .imei("  IMEI-1  ")
            .build();

    // Act
    initializer.initialize(wallet);

    // Assert
    assertEquals("12345678", wallet.getDocumentNumber());
    assertEquals("999111222", wallet.getPhoneNumber());
    assertEquals("john@mail.com", wallet.getEmail());
    assertEquals("IMEI-1", wallet.getImei());
    assertEquals(BigDecimal.ZERO, wallet.getBalance());
    assertEquals(YankiWalletStatus.ACTIVE, wallet.getStatus());
    assertNotNull(wallet.getCreatedAt());
    assertNotNull(wallet.getUpdatedAt());
  }

  @Test
  @DisplayName("Should keep an explicitly provided initial balance and normalize passport")
  void shouldBeKeepProvidedBalance() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.PASSPORT)
            .documentNumber(" ab123456 ")
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .balance(new BigDecimal("150.00"))
            .build();

    // Act
    initializer.initialize(wallet);

    // Assert
    assertEquals("AB123456", wallet.getDocumentNumber());
    assertEquals(new BigDecimal("150.00"), wallet.getBalance());
    assertTrue(wallet.isActive());
  }

  @Test
  @DisplayName("Should accept a valid 9-digit CE document")
  void shouldAcceptValidCeDocument() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.CE)
            .documentNumber("123456789")
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .build();

    // Act
    initializer.initialize(wallet);

    // Assert
    assertEquals("123456789", wallet.getDocumentNumber());
    assertTrue(wallet.isActive());
  }

  @Test
  @DisplayName("Should reject a DNI that does not contain exactly eight digits")
  void shouldBeRejectInvalidDni() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.DNI)
            .documentNumber("1234")
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .build();

    // Act & Assert
    BusinessRuleException error = assertThrows(
            BusinessRuleException.class, () -> initializer.initialize(wallet));
    assertEquals(
            "Invalid DNI format: DNI must contain exactly 8 numeric digits.", error.getMessage());
  }

  @Test
  @DisplayName("Should reject a CE document that does not contain exactly nine digits")
  void shouldBeRejectInvalidCeDocument() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.CE)
            .documentNumber("A12345678")
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .build();

    // Act & Assert
    BusinessRuleException error = assertThrows(
            BusinessRuleException.class, () -> initializer.initialize(wallet));
    assertEquals(
            "Invalid CE format: Carnet Extranjeria must contain exactly 9 numeric digits.",
            error.getMessage());
  }

  @Test
  @DisplayName("Should reject a PASSPORT document with an invalid format")
  void shouldBeRejectInvalidPassportDocument() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.PASSPORT)
            .documentNumber("ABC")
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .build();

    // Act & Assert
    BusinessRuleException error = assertThrows(
            BusinessRuleException.class, () -> initializer.initialize(wallet));
    assertEquals(
            "Invalid PASSPORT format: Passport must contain 6 to 12 alphanumeric characters.",
            error.getMessage());
  }

  @Test
  @DisplayName("Should reject a null document number")
  void shouldRejectNullDocumentNumber() {
    // Arrange
    YankiWallet wallet = YankiWallet.builder()
            .documentType(YankiDocumentType.DNI)
            .documentNumber(null)
            .phoneNumber("999111222")
            .email("john@mail.com")
            .imei("IMEI-1")
            .build();

    // Act & Assert
    assertThrows(BusinessRuleException.class, () -> initializer.initialize(wallet));
  }
}