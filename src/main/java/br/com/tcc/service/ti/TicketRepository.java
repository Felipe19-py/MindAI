package br.com.tcc.service.ti;

import br.com.tcc.model.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

/**
 * Repositório de Tickets — declarado aqui para ficar perto do serviço de TI.
 */
@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findByProprietarioOrderByDataCriacaoDesc(String proprietario);
    List<Ticket> findByStatusOrderByDataCriacaoDesc(String status);
    List<Ticket> findByPrioridadeOrderByDataCriacaoDesc(String prioridade);
}
