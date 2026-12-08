package cl.veterinariasanmarcos.veterinaria_backend.controller;
import cl.veterinariasanmarcos.veterinaria_backend.dto.*;
import cl.veterinariasanmarcos.veterinaria_backend.services.CompraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/compras") @RequiredArgsConstructor
public class CompraController {
 private final CompraService compras;
 @PostMapping @ResponseStatus(HttpStatus.CREATED)
 public CompraResponse registrar(Authentication auth,@Valid @RequestBody CompraRequest request){
  return compras.registrar(Long.valueOf(auth.getName()),request);
 }
}
