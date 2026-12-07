package br.com.tcc.service.agente;

import br.com.tcc.model.MensagemAgente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MensagemAgenteRepository extends JpaRepository<MensagemAgente, Long> {
    List<MensagemAgente> findByAgenteIdOrderByIdAsc(UUID agenteId);
    List<MensagemAgente> findTop12ByAgenteIdOrderByIdDesc(UUID agenteId);
}
