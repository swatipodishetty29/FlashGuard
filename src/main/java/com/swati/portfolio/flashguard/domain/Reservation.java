package com.swati.portfolio.flashguard.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="reservations", uniqueConstraints=@UniqueConstraint(columnNames="idempotencyKey"))
public class Reservation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private String sku;
 @Column(nullable=false) private int quantity;
 @Column(nullable=false,unique=true) private String idempotencyKey;
 @Column(nullable=false) private String status;
 @Column(nullable=false) private Instant expiresAt;
 @Column(nullable=false) private Instant createdAt;
 protected Reservation(){}
 public Reservation(String sku,int q,String key,Instant expiry){this.sku=sku;quantity=q;idempotencyKey=key;expiresAt=expiry;createdAt=Instant.now();status="HELD";}
 public Long getId(){return id;} public String getSku(){return sku;} public int getQuantity(){return quantity;}
 public String getIdempotencyKey(){return idempotencyKey;} public String getStatus(){return status;}
 public Instant getExpiresAt(){return expiresAt;} public void setStatus(String s){status=s;}
 public void setExpiresAt(Instant expiresAt) {
    this.expiresAt = expiresAt;
}
}

