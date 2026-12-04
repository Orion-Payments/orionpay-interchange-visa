# OrionPay Interchange Visa

Este microsserviço é responsável por processar arquivos de liquidação (Settlement) e intercâmbio da rede Visa (especificamente os arquivos TC50/VSS). Sua função principal é atuar como o motor de conciliação financeira, comparando as liquidações enviadas pela bandeira Visa com as autorizações processadas internamente pela OrionPay.

O sistema é projetado para garantir resiliência, rastreabilidade financeira e alto desempenho no processamento de grandes volumes de dados.

## Propósito e Funcionalidades Principais

*   **Processamento de Arquivos Visa**: Leitura e parsing de arquivos TC50/VSS.
*   **Conciliação Financeira**: Comparação de transações Visa com autorizações internas da OrionPay.
*   **Identificação de Discrepâncias**: Detecção e marcação de transações `DISPUTED` ou `UNMATCHED`.
*   **Rastreabilidade**: Registro detalhado do ciclo de vida de cada transação para auditoria.

## Arquitetura

O projeto adota a **Arquitetura Hexagonal (Ports and Adapters)** em conjunto com **Domain-Driven Design (DDD)**. Esta abordagem isola as regras de negócio complexas do intercâmbio Visa de detalhes tecnológicos (banco de dados, frameworks como Spring, formatos de arquivos).

A orquestração do processamento dos arquivos é realizada utilizando **Spring Batch**.

### Estrutura Multi-Módulo

O projeto é dividido em três módulos principais, cada um com responsabilidades claras:

1.  **[Core / Domínio (`orionpay-domain-visa`)](./orionpay-domain-visa/README.md)**
    *   Contém a lógica de negócio central, modelos ricos, Value Objects, casos de uso e as interfaces (Ports) que definem as interações externas. Não possui dependências de frameworks de infraestrutura.

2.  **[Infraestrutura (`orionpay-infra-visa`)](./orionpay-infra-visa/README.md)**
    *   Implementa as interfaces (Adapters) definidas no domínio. Inclui Entidades JPA, repositórios Spring Data, Mappers (MapStruct) e adaptadores para comunicação externa.

3.  **[Aplicação / Incoming (`orionpay-incoming-visa`)](./orionpay-incoming-visa/README.md)**
    *   Ponto de entrada do sistema. Contém a configuração do Spring Batch, `Tasklets`, `ItemReaders` para parsing de arquivos de texto posicional (Fixed-Length) e `Controllers` REST para iniciar os Jobs.

## Regras de Negócio de Conciliação

O processo de conciliação é o cerne deste microsserviço, aplicando as seguintes regras:

1.  **Chave de Conciliação**: A identificação única de uma transação para conciliação entre o arquivo Visa e a base interna da OrionPay é feita pela concatenação dos seguintes campos do arquivo TC50:
    *   `Transaction Code (TC)`
    *   `Cardholder Number (PAN)`
    *   `Transaction Amount`
    *   `Acquirer's Reference Number (ARN)`
    *   `Transaction Date and Time`

2.  **Matching (Casamento)**: Uma transação do arquivo Visa é considerada `MATCHED` se uma transação correspondente for encontrada na base de dados da OrionPay com a mesma chave de conciliação e com o status `AUTHORIZED`.

3.  **Disputa (Dispute)**: Se uma transação do arquivo Visa possui uma chave de conciliação correspondente na base da OrionPay, mas o `Transaction Amount` diverge, a transação é marcada como `DISPUTED`. Isso sinaliza a necessidade de análise e resolução manual ou semi-automática.

4.  **Não Casada (Unmatched)**:
    *   `UNMATCHED_VISA`: Uma transação presente no arquivo da Visa que não foi encontrada na base da OrionPay. Indica uma possível falha de autorização ou erro de origem.
    *   `UNMATCHED_ORIONPAY`: (Regra inversa) Uma transação autorizada na OrionPay que não aparece no arquivo de liquidação da Visa após um período definido. Requer investigação.

## Tabelas Envolvidas

| Tabela                     | Propósito                                                                                                                            |
| :------------------------- | :----------------------------------------------------------------------------------------------------------------------------------- |
| `visa_file_control`        | Metadados de cada arquivo processado (nome, data, status - `PROCESSING`, `COMPLETED`, `FAILED`, totais).                             |
| `visa_settlement_trx`      | Armazena cada transação (TC50 TCR0) lida do arquivo, com seu status de conciliação (`PENDING`, `MATCHED`, etc.).                     |
| `orionpay_authorization`   | Tabela interna (de outro sistema) contendo as autorizações de pagamento da OrionPay, utilizada para o matching.                      |
| `audit_log_base`           | Registra cada etapa do ciclo de vida de uma transação para garantir rastreabilidade e auditoria.                                     |
| `dispute_resolution`       | Armazena transações em disputa, incluindo o motivo da divergência e o status da resolução.                                          |

## Fluxo de Processamento Detalhado (Spring Batch Pipeline)

O processamento de um arquivo Visa TC50 segue o seguinte pipeline, orquestrado pelo módulo `incoming`:

1.  **Inicialização do Job**:
    *   Um endpoint REST (`/api/visa/jobs/settlement/start`) é acionado com o caminho do arquivo.
    *   O `VisaJobListener` cria um registro na `visa_file_control` com status `PROCESSING` e um UUID de correlação.

2.  **Leitura do Cabeçalho (`ReadVisaHeaderStep`)**:
    *   Um `Tasklet` lê a primeira linha do arquivo (registro TCR90).
    *   Valida a integridade do arquivo Visa e extrai metadados (BIN de origem, data de transmissão), armazenando-os no `JobExecutionContext`.

3.  **Processamento e Persistência das Transações (`VisaSettlementStep`)**:
    *   **ItemReader**: Um `FlatFileItemReader` realiza o parsing posicional (Fixed-Length) de cada linha TC50 TCR0.
    *   **ItemProcessor**: Converte a linha em um objeto de domínio (`VisaTransaction`), aplica validações iniciais e define o status como `PENDING`.
    *   **ItemWriter**: Um `JpaItemWriter` salva as transações em lote na tabela `visa_settlement_trx`. Um `CompositeItemWriter` pode registrar a linha bruta na `audit_log_base`.
    *   **Tolerância a Falhas**: O step é configurado com `skipLimit` para logar e pular linhas com formato inválido, sem interromper o processamento do lote.

4.  **Conciliação Financeira (`ReconciliationStep`)**:
    *   **ItemReader**: Um `JpaPagingItemReader` lê as transações da `visa_settlement_trx` com status `PENDING` em páginas.
    *   **ItemProcessor**: Para cada `VisaTransaction`, invoca um serviço de domínio (`ReconciliationService`) que constrói a chave de conciliação e consulta a tabela `orionpay_authorization`. Com base nas regras de negócio, o serviço retorna o novo status: `MATCHED`, `DISPUTED` ou `UNMATCHED_VISA`.
    *   **ItemWriter**: O `JpaItemWriter` atualiza o status das transações na `visa_settlement_trx`.

5.  **Finalização do Job**:
    *   Em caso de sucesso, o `VisaJobListener` atualiza o registro na `visa_file_control` para `COMPLETED`, preenchendo os totais de registros e valor financeiro.
    *   Em caso de falha, o status é alterado para `FAILED` e uma notificação pode ser enviada.

## Status de Transação

| Status              | Descrição                                                                                             | Tabela Principal        | Ação Sugerida                                   |
| :------------------ | :---------------------------------------------------------------------------------------------------- | :---------------------- | :---------------------------------------------- |
| `PENDING`           | Transação recém-lida do arquivo, aguardando o processo de conciliação.                                | `visa_settlement_trx`   | Nenhuma (estado transitório).                   |
| `MATCHED`           | A transação Visa corresponde a uma autorização interna da OrionPay.                                   | `visa_settlement_trx`   | Nenhuma (processo finalizado com sucesso).      |
| `DISPUTED`          | A transação corresponde, mas há divergência de valores.                                               | `dispute_resolution`    | Análise manual ou semi-automática necessária.   |
| `UNMATCHED_VISA`    | A transação veio no arquivo Visa, mas não foi encontrada na base da OrionPay.                         | `visa_settlement_trx`   | Investigar o motivo da ausência na autorização. |
| `ERROR`             | A linha do arquivo não pôde ser processada devido a um erro de formato ou dados inválidos.            | `audit_log_base` (log)  | Corrigir o dado na origem, se possível.         |

## Tecnologias Utilizadas

*   Java 21
*   Spring Boot 3.x
*   Spring Batch
*   Spring Data JPA
*   PostgreSQL
*   MapStruct (Para mapeamento DTO -> Domínio -> Entity)
*   Lombok

## Como Executar

O projeto é empacotado através do módulo raiz (que atua como agregador POM).

```bash
# Para compilar e gerar os JARs de todos os módulos
mvn clean install

# Para executar a aplicação (O entrypoint está no módulo incoming)
# A partir do diretório raiz:
java -jar orionpay-incoming-visa/target/orionpay-incoming-visa-0.0.1-SNAPSHOT.jar
```

Para iniciar um Job de processamento de arquivo via API REST:

```bash
curl -X POST "http://localhost:8080/api/visa/jobs/settlement/start?fileName=caminho/para/o/arquivo/TC50.txt"
```
