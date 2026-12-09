package ma.enset.synthese.ebank.domain;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="bank_idempotency")
public class BankIdempotency {
 @Id @Column(length=64) private String id;
 @Column(nullable=false,length=64) private String requestHash;
 @Column(length=4096) private String responseJson;
 @Column(nullable=false) private Instant createdAt;
 protected BankIdempotency(){}
}
