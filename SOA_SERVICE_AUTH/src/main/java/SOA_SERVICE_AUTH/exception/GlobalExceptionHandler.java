package SOA_SERVICE_AUTH.exception;


import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;

public class GlobalExceptionHandler {
    @ExceptionHandler(UserAlreadyExistsException.class)

    public ResponseEntity<ErrorResponse> handleUserExists(UserAlreadyExistsException ex){
        var error= ErrorResponse.builder()
                .errorStatus(HttpStatus.CONFLICT.value())
                .errorCode("USER_ALREADY_EXISTS")
                .errorMessage(ex.getMessage())
                .errorTimeStamp(System.currentTimeMillis())
                .build();

        return new ResponseEntity<>(error,HttpStatus.CONFLICT);

    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRefreshToken(InvalidRefreshTokenException ex){
        var error=ErrorResponse.builder()
                .errorStatus(HttpStatus.UNAUTHORIZED.value())
                .errorCode("INVALID_REFRESH_TOKEN")
                .errorMessage(ex.getMessage())
                .errorTimeStamp(System.currentTimeMillis())
                .build();

        return new ResponseEntity<>(error,HttpStatus.UNAUTHORIZED);
    }



}
