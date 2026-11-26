package com.pe.pivot.yanki.application.support;

import com.pe.pivot.yanki.domain.exception.BusinessRuleException;
import com.pe.pivot.yanki.domain.model.YankiDocumentType;
import com.pe.pivot.yanki.domain.model.YankiWallet;
import com.pe.pivot.yanki.domain.model.YankiWalletStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Domain Initializer validating identity document rules and setting default wallet state (SRP).
 */
@Component
public class YankiWalletDomainInitializer {

  // Validates the identity document type and number according to business rules.
  /**
   * Validates document format and populates default fields on a new YankiWallet.
   *
   * @param wallet the incoming YankiWallet
   */
  public void initialize(YankiWallet wallet) {
    wallet.setDocumentNumber(
            wallet.getDocumentType().validateAndNormalize(wallet.getDocumentNumber()));
    wallet.setPhoneNumber(wallet.getPhoneNumber().trim());
    wallet.setEmail(wallet.getEmail().trim().toLowerCase());
    wallet.setImei(wallet.getImei().trim());
    wallet.setBalance(Optional.ofNullable(wallet.getBalance()).orElse(BigDecimal.ZERO));
    wallet.setStatus(YankiWalletStatus.ACTIVE);
    Instant now = Instant.now();
    wallet.setCreatedAt(now);
    wallet.setUpdatedAt(now);
  }
}
