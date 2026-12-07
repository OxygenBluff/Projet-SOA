package SOA_SERVICE_AUTH.exception;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ErrorResponse {
    private int errorStatus;
    private String errorMessage;
    private String errorCode;
    private long errorTimeStamp;
}
