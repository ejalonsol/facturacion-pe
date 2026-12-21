package pe.facturacion.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.auth.AuthDtos.CambiarClaveRequest;
import pe.facturacion.auth.AuthDtos.LoginRequest;
import pe.facturacion.auth.AuthDtos.Sesion;
import pe.facturacion.common.ApiException;
import pe.facturacion.common.AppProperties;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    static final String COOKIE = "rt";

    private final AuthService auth;
    private final AppProperties props;

    public AuthController(AuthService auth, AppProperties props) {
        this.auth = auth;
        this.props = props;
    }

    @PostMapping("/login")
    public ResponseEntity<Sesion> login(@Valid @RequestBody LoginRequest req) {
        return conCookie(auth.login(req.email(), req.password()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<Sesion> refresh(@CookieValue(name = COOKIE, required = false) String token) {
        try {
            return conCookie(auth.refresh(token));
        } catch (ApiException e) {
            // Sesión no válida: se borra la cookie para que el cliente no siga reintentando con ella.
            return ResponseEntity.status(e.getStatus())
                    .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                    .build();
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String token) {
        auth.logout(token);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .build();
    }

    @GetMapping("/me")
    public Sesion me() {
        return auth.sesionActual();
    }

    @PostMapping("/cambiar-clave")
    public ResponseEntity<Void> cambiarClave(@Valid @RequestBody CambiarClaveRequest req) {
        auth.cambiarClave(req.actual(), req.nueva());
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<Sesion> conCookie(AuthService.Emision e) {
        ResponseCookie c = cookie(e.refreshToken(), Duration.ofDays(props.jwt().refreshDays()));
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, c.toString()).body(e.sesion());
    }

    private ResponseCookie cookie(String valor, Duration vida) {
        return ResponseCookie.from(COOKIE, valor)
                .httpOnly(true)
                .secure(props.cookie().secure())
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(vida)
                .build();
    }
}
