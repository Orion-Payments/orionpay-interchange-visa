package orionpay.interchange;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Interchange Visa: gera a compensação (agendada no corte do dia, ou por REST) e processa a liquidação que a Visa
 * devolve na pasta de entrada (Camel). Nenhum job roda na subida.
 */
@SpringBootApplication
@EnableScheduling
public class OrionpayIncomingVisaApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrionpayIncomingVisaApplication.class, args);
    }
}
