package br.com.tcc.service.agente;

import br.com.tcc.model.Agente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AgenteRepository extends JpaRepository<Agente, UUID> {
    List<Agente> findByProprietarioOrderByCriadoEmDesc(String proprietario);
    Optional<Agente> findByIdAndProprietario(UUID id, String proprietario);
}
