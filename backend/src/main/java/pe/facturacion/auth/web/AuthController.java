package pe.facturacion.auth.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.facturacion.auth.aplicacion.AuthService;
import pe.facturacion.auth.aplicacion.ModelosSesion.Emision;
import pe.facturacion.auth.aplicacion.ModelosSesion.Sesion;
import pe.facturacion.auth.web.AuthDtos.CambiarClaveRequest;
import pe.facturacion.auth.web.AuthDtos.LoginRequest;
import pe.facturacion.common.error.NoAutenticadoException;
import pe.facturacion.common.config.AppProperties;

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
        } catch (NoAutenticadoException e) {
            // Sesión no válida: se borra la cookie para que el cliente no siga reintentando con ella.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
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

    private ResponseEntity<Sesion> conCookie(Emision e) {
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
