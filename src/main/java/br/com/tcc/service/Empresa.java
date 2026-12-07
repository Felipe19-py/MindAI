package br.com.tcc.service;

import br.com.tcc.service.agente.AcessoAgente;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class Empresa {
    private final JdbcTemplate db;
    private final AcessoAgente acesso;
    private final org.springframework.beans.factory.ObjectProvider<HttpServletRequest> req;
    private final org.springframework.beans.factory.ObjectProvider<HttpServletResponse> res;

    public String dono() {
        return acesso.proprietario(req.getObject(),res.getObject());
    }

    public String perfil(String dono) {
        return db.query("select perfil from empresa where dono=?", (rs,i)->rs.getString(1),dono)
                .stream().findFirst().orElse("");
    }
}
