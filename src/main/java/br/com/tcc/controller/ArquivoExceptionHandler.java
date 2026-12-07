package br.com.tcc.controller;

import br.com.tcc.dto.Dtos.ChatResponse;
import br.com.tcc.service.ArquivoInvalidoException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
public class ArquivoExceptionHandler {
    @ExceptionHandler(ArquivoInvalidoException.class)
    public ResponseEntity<ChatResponse> arquivoInvalido(ArquivoInvalidoException erro) {
        return ResponseEntity.badRequest().body(ChatResponse.erro(erro.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ChatResponse> arquivoGrande(MaxUploadSizeExceededException erro) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ChatResponse.erro("O limite é de 5 MB por arquivo."));
    }
}
