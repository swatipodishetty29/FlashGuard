package com.swati.portfolio.flashguard.api;
import com.swati.portfolio.flashguard.domain.*;
import com.swati.portfolio.flashguard.service.FlashSaleService;
import jakarta.validation.Valid; import jakarta.validation.constraints.*;
import org.springframework.http.*; import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api")
public class ApiController {
 private final FlashSaleService service; public ApiController(FlashSaleService s){service=s;}
 public record StockRequest(@NotBlank String sku,@Min(1) @Max(1000000) int quantity){}
 public record ReserveRequest(@NotBlank String sku,@Min(1) @Max(20) int quantity){}
 public record StockResponse(String sku,int available,int reserved){}
 public record ReservationResponse(Long id,String sku,int quantity,String status,java.time.Instant expiresAt){}
 @PostMapping("/inventory") public StockResponse create(@Valid @RequestBody StockRequest r){
  InventoryItem i=service.addStock(r.sku(),r.quantity()); return new StockResponse(i.getSku(),i.getAvailable(),i.getReserved());
 }
 @GetMapping("/inventory/{sku}") public StockResponse stock(@PathVariable String sku){
  InventoryItem i=service.stock(sku); return new StockResponse(i.getSku(),i.getAvailable(),i.getReserved());
 }
 @PostMapping("/reservations") public ResponseEntity<ReservationResponse> reserve(@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ReserveRequest r){
  Reservation x=service.reserve(r.sku(),r.quantity(),key); return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(x));
 }
 @PostMapping("/reservations/{id}/confirm") public ReservationResponse confirm(@PathVariable Long id){return toResponse(service.confirm(id));}
 @PostMapping("/reservations/{id}/cancel") public ReservationResponse cancel(@PathVariable Long id){return toResponse(service.cancel(id));}
 private ReservationResponse toResponse(Reservation r){return new ReservationResponse(r.getId(),r.getSku(),r.getQuantity(),r.getStatus(),r.getExpiresAt());}
}
