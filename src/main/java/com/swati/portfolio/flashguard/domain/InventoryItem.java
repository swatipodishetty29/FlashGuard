package com.swati.portfolio.flashguard.domain;
import jakarta.persistence.*;
@Entity @Table(name="inventory_items")
public class InventoryItem {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false, unique=true) private String sku;
 @Column(nullable=false) private int available;
 @Column(nullable=false) private int reserved;
 protected InventoryItem() {}
 public InventoryItem(String sku,int quantity){this.sku=sku;this.available=quantity;this.reserved=0;}
 public Long getId(){return id;} public String getSku(){return sku;}
 public int getAvailable(){return available;} public int getReserved(){return reserved;}
}
