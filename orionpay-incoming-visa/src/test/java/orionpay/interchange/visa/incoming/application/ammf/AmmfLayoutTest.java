package orionpay.interchange.visa.incoming.application.ammf;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cadastro de lojistas (AMMF, TC 50) no layout do sistema de referência. O arquivo gerado aqui é o mesmo que o
 * simulador lê no teste dele (visanet-admin-backend, AmmfLayoutTest, src/test/resources/base2/ammf.txt).
 */
class AmmfLayoutTest {

    static final LocalDate DIA = LocalDate.of(2026, 12, 9);

    static List<AmmfLayout.Merchant> lojistas() {
        return List.of(
                new AmmfLayout.Merchant("12.345.678/0001-95", "Atacado Orion LTDA", "Av Paulista,1000,Bela Vista",
                        "São Paulo", "SP", "01310-100", "5411", LocalDate.of(2026, 11, 2)),
                new AmmfLayout.Merchant("11222333000000", "Merchant Lojista 1 LTDA", "", null, null, null, null,
                        LocalDate.of(2026, 10, 1)));
    }

    @Test
    void tc50ComCincoRegistrosPorLojistaNasPosicoesDoBaseII() throws Exception {
        String texto = AmmfLayout.file("498765", "10000001", DIA, lojistas());
        List<String> l = texto.lines().toList();
        assertThat(l).hasSize(1 + 2 * 5 + 2).allSatisfy(x -> assertThat(x).hasSize(168));
        assertThat(l.get(0)).startsWith("90498765" + "26343");

        String t0 = l.get(1), t1 = l.get(2), t2 = l.get(3), t3 = l.get(4), t4 = l.get(5);
        assertThat(t0.substring(0, 22)).isEqualTo("5000" + "400000" + "498765" + "AMMF03"); // destino Visa, origem, serviço
        assertThat(t0.substring(46, 52)).isEqualTo("498765");                                // CIB 47-52
        assertThat(t0.substring(52, 60)).isEqualTo("10000001");                              // BID 53-60
        assertThat(t0.substring(60, 90).trim()).isEqualTo("12345678000195");                 // código na adquirente
        assertThat(t1.substring(4, 79).trim()).isEqualTo("ATACADO ORION LTDA");              // nome fantasia
        assertThat(t1.substring(154, 168)).isEqualTo("12345678000195");                     // CNPJ 155-168
        assertThat(t2.substring(124, 153).trim()).isEqualTo("SAO PAULO");                    // cidade 125-153
        assertThat(t2.substring(153, 155)).isEqualTo("SP");
        assertThat(t2.substring(155, 165).trim()).isEqualTo("01310100");
        assertThat(t2.substring(165, 168)).isEqualTo("076");
        assertThat(t3.substring(4, 8)).isEqualTo("5411");                                    // MCC 1
        assertThat(t3.charAt(104)).isEqualTo('0');                                           // pessoa jurídica
        assertThat(t3.substring(160, 168)).isEqualTo("20261102");                            // credenciamento
        assertThat(t4.substring(4, 25)).isEqualTo("498765" + "12345678000195 ");             // BIN + Card Acceptor ID
        assertThat(l.get(l.size() - 1).substring(30, 42)).isEqualTo("000000000002");        // 2 lojistas no trailer

        // fixture do teste do simulador (copiar para visanet-admin-backend/src/test/resources/base2/ammf.txt)
        Files.writeString(Path.of("target", "ammf-fixture.txt"), texto);
    }

    @Test
    void leORetornoIdERj() {
        String prefixo = "5000" + "498765" + "400000" + "AMMF03" + " ".repeat(15) + "  " + " " + "000" + "   ";
        String id = prefixo + "ID" + "498765" + "10000001" + String.format("%-30s", "12345678000195") + "V00000000000001";
        String rj = prefixo + "RJ" + "498765" + "10000001" + String.format("%-30s", "11222333000000")
                + "000001111111000000000" + "CNPJ/CPF invalido";
        List<AmmfLayout.Answer> r = AmmfLayout.parseReturn(String.join("\n", "90400000" + "26343", id, rj));
        assertThat(r).hasSize(2);
        assertThat(r.get(0).accepted()).isTrue();
        assertThat(r.get(0).visaAmmfId()).isEqualTo("V00000000000001");
        assertThat(r.get(1).accepted()).isFalse();
        assertThat(r.get(1).merchantId()).isEqualTo("11222333000000");
        assertThat(r.get(1).reasons()).containsExactly("CNPJ/CPF inválido", "Endereço ausente", "Cidade ausente",
                "UF inválida", "CEP inválido", "País inválido", "MCC inválido ou ausente");
    }
}
