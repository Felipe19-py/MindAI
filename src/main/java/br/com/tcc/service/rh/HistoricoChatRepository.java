package br.com.tcc.service.rh;

import br.com.tcc.model.HistoricoChat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface HistoricoChatRepository extends JpaRepository<HistoricoChat, Long> {
    List<HistoricoChat> findBySetorOrderByDataHoraAsc(String setor);
}
