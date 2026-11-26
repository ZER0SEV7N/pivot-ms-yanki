package com.pe.pivot.yanki.domain.model;

import com.pe.pivot.yanki.domain.exception.BusinessRuleException;
import java.util.regex.Pattern;

/**
 * Rich Enumeration representing official identification document types
 * accepted for Yanki mobile wallets, aligned with ms-customer rules.
 */
public enum YankiDocumentType {
  DNI(Pattern.compile("^\\d{8}$"), "DNI must contain exactly 8 numeric digits."),
  CE(Pattern.compile("^\\d{9}$"),
          "Carnet Extranjeria must contain exactly 9 numeric digits."),
  PASSPORT(Pattern.compile("^[A-Za-z0-9]{6,12}$"),
          "Passport must contain 6 to 12 alphanumeric characters.");

  private final Pattern pattern;
  private final String errorMessage;

  YankiDocumentType(Pattern pattern, String errorMessage) {
    this.pattern = pattern;
    this.errorMessage = errorMessage;
  }

  /**
   * Validates the document number against the enum's regex and normalizes it.
   *
   * @param value raw document number
   * @return trimmed and uppercase normalized document number
   */
  public String validateAndNormalize(String value) {
    if (value == null || !pattern.matcher(value.trim()).matches()) {
      throw new BusinessRuleException("Invalid " + this.name() + " format: " + this.errorMessage);
    }
    return value.trim().toUpperCase();
  }
}