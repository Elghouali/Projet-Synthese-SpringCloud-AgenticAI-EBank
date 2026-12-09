package ma.enset.synthese.ebank.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.synthese.ebank.domain.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

@Service
public class BankIdempotencyService {
 private final JdbcTemplate jdbc;
 private final ObjectMapper mapper;
 private final TransactionTemplate tx;
 public BankIdempotencyService(JdbcTemplate jdbc,ObjectMapper mapper,PlatformTransactionManager manager){
  this.jdbc=jdbc;this.mapper=mapper;this.tx=new TransactionTemplate(manager);
 }
 public record AccountResult(String id,Long customerId,AccountType type,@com.fasterxml.jackson.databind.annotation.JsonSerialize(using=com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class) BigDecimal balance,Instant createdAt){
  static AccountResult from(BankAccount a){return new AccountResult(a.getId(),a.getCustomerId(),a.getType(),a.getBalance(),a.getCreatedAt());}
 }
 private record Stored(String hash,String json){}
 // The claim, banking change, history and original response share a database transaction.
 // A concurrent duplicate waits on the unique constraint; a failed mutation rolls back the claim.
 public AccountResult execute(String actor,String key,List<String> command,Supplier<BankAccount> mutation){
  if(actor==null||actor.isBlank())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  if(key==null||!key.matches("[A-Za-z0-9._-]{16,128}"))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid Idempotency-Key");
  String id=digest(json(List.of(actor,key))), hash=digest(json(command));
  Stored existing=find(id);
  if(existing!=null)return replay(existing,hash);
  try{
   return Objects.requireNonNull(tx.execute(status->{
    jdbc.update("INSERT INTO bank_idempotency (id,request_hash,created_at) VALUES (?,?,?)",id,hash,Timestamp.from(Instant.now()));
    AccountResult result=AccountResult.from(mutation.get());
    jdbc.update("UPDATE bank_idempotency SET response_json=? WHERE id=?",json(result),id);
    return result;
   }));
  }catch(DuplicateKeyException ex){
   Stored committed=find(id);
   if(committed==null)throw ex;
   return replay(committed,hash);
  }
 }
 private Stored find(String id){
  return jdbc.query("SELECT request_hash,response_json FROM bank_idempotency WHERE id=?",
   (rs,n)->new Stored(rs.getString(1),rs.getString(2)),id).stream().findFirst().orElse(null);
 }
 private AccountResult replay(Stored s,String hash){
  if(!s.hash().equals(hash))throw new ResponseStatusException(HttpStatus.CONFLICT,"Idempotency-Key already used for a different operation");
  try{return mapper.readValue(s.json(),AccountResult.class);}catch(JsonProcessingException ex){throw new IllegalStateException("Invalid committed response",ex);}
 }
 private String json(Object value){
  try{return mapper.writeValueAsString(value);}catch(JsonProcessingException ex){throw new IllegalStateException("Cannot serialize banking command",ex);}
 }
 private static String digest(String value){
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
  catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
 }
}
