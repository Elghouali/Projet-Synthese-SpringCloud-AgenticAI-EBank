package ma.enset.synthese.ebank.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="bank_accounts")
public class BankAccount {
 @Id private String id;
 @Column(nullable=false) private Long customerId;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private AccountType type;
 @Column(nullable=false,precision=19,scale=2) private BigDecimal balance;
 @Column(nullable=false) private Instant createdAt;
 @Version private Long version;
 protected BankAccount(){}
 public BankAccount(Long customerId,AccountType type,BigDecimal initialBalance){
  if(customerId==null || type==null || initialBalance==null || initialBalance.signum()<0 || !validMoney(initialBalance))throw new IllegalArgumentException("Invalid account creation");
  this.id=UUID.randomUUID().toString();this.customerId=customerId;this.type=type;this.balance=initialBalance.setScale(2);this.createdAt=Instant.now();
 }
 public String getId(){return id;} public Long getCustomerId(){return customerId;}
 public AccountType getType(){return type;} @com.fasterxml.jackson.databind.annotation.JsonSerialize(using=com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class) public BigDecimal getBalance(){return balance;}
 public Instant getCreatedAt(){return createdAt;}
 public void deposit(BigDecimal amount){requirePositive(amount);BigDecimal next=balance.add(amount);if(!validMoney(next))throw new IllegalArgumentException("Balance exceeds supported precision");balance=next.setScale(2);}
 public void withdraw(BigDecimal amount){requirePositive(amount);if(balance.compareTo(amount)<0)throw new IllegalArgumentException("Insufficient funds");balance=balance.subtract(amount).setScale(2);}
 public static void requirePositive(BigDecimal amount){if(amount==null || amount.signum()<=0 || !validMoney(amount))throw new IllegalArgumentException("Amount must be positive with at most two decimals and 17 integer digits");}
 private static boolean validMoney(BigDecimal amount){return amount.stripTrailingZeros().scale()<=2 && amount.abs().compareTo(new BigDecimal("100000000000000000"))<0;}
}
