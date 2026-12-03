# Modelo de domínio

Responsável: Henrique Jochen, em alinhamento com Thiago para Plantio.

Talhão, Cultura e Plantio estão implementados. O diagrama corresponde às tabelas criadas pelas migrations V1–V4 e aos relacionamentos JPA de Plantio. A tabela usuarios (V5, autenticação da Carta C4) é descrita ao final e não se relaciona com o domínio.

## Diagrama ER

```mermaid
erDiagram
    TALHOES ||--o{ PLANTIOS : recebe
    CULTURAS ||--o{ PLANTIOS : utiliza
    TALHOES {
        bigint id PK
        varchar nome
        numeric area_hectares
        boolean irrigado
    }
    CULTURAS {
        bigint id PK
        varchar nome
        integer ciclo_dias
        boolean exige_irrigacao
    }
    PLANTIOS {
        bigint id PK
        bigint talhao_id FK
        bigint cultura_id FK
        numeric area_hectares
        date data_plantio
        date previsao_colheita
        date data_colheita
    }
```

Um talhão pode ter zero ou muitos plantios; uma cultura pode aparecer em zero ou muitos plantios. Cada plantio pertence a exatamente um talhão e uma cultura. As duas chaves estrangeiras ficam em plantios, sem exclusão em cascata.

## Talhão — implementado

Tabela: talhoes. Migration: V1__criar_talhoes.sql (ajustada por V4__remover_regras_de_negocio_do_banco.sql).

| Coluna | Tipo SQL | Atributo Java | Obrigatório / restrição |
|---|---|---|---|
| id | BIGINT | Long id | Chave primária gerada por identidade |
| nome | VARCHAR(100) | String nome | NOT NULL; DTO exige nome não vazio e até 100 caracteres |
| area_hectares | NUMERIC(12,2) | BigDecimal areaHectares | NOT NULL; DTO e Service exigem área positiva (mínimo 0,01 no DTO, até 10 dígitos inteiros e 2 decimais) |
| irrigado | BOOLEAN | boolean irrigado | NOT NULL; DTO usa Boolean com @NotNull para distinguir ausência de false |

## Cultura — implementada

Tabela: culturas. Migration: V2__criar_culturas.sql (ajustada por V4__remover_regras_de_negocio_do_banco.sql).

| Coluna | Tipo SQL | Atributo Java | Obrigatório / restrição |
|---|---|---|---|
| id | BIGINT | Long id | Chave primária gerada por identidade |
| nome | VARCHAR(100) | String nome | NOT NULL; DTO exige nome não vazio e até 100 caracteres |
| ciclo_dias | INTEGER | Integer cicloDias | NOT NULL; limites entre 1 e 3650 validados no DTO e no Service |
| exige_irrigacao | BOOLEAN | boolean exigeIrrigacao | NOT NULL; DTO usa Boolean com @NotNull, aceitando false |

Os mappers de Talhão e Cultura removem espaços no início e no fim do nome antes da persistência. Os DTOs de cadastro não incluem ID.

## Plantio — implementado

Tabela: plantios. Migration: V3__criar_plantios.sql (ajustada por V4__remover_regras_de_negocio_do_banco.sql). Possui índices por cultura e por talhão (`idx_plantios_cultura` e `idx_plantios_talhao`), mantendo apenas integridade estrutural (`PRIMARY KEY`, `FOREIGN KEY` e `NOT NULL`) no banco e delegando todas as regras de negócio e validações temporais/numéricas à aplicação.

| Coluna | Tipo SQL | Atributo Java | Obrigatório / relação |
|---|---|---|---|
| id | BIGINT | Long id | Chave primária gerada por identidade |
| talhao_id | BIGINT | Talhao talhao | NOT NULL; FK para talhoes.id; @ManyToOne |
| cultura_id | BIGINT | Cultura cultura | NOT NULL; FK para culturas.id; @ManyToOne |
| area_hectares | NUMERIC(12,2) | BigDecimal areaHectares | NOT NULL; positiva validada na aplicação, com a mesma precisão de Talhão |
| data_plantio | DATE | LocalDate dataPlantio | NOT NULL |
| previsao_colheita | DATE | LocalDate previsaoColheita | NOT NULL; calculada e validada no Service |
| data_colheita | DATE | LocalDate dataColheita | Opcional; nula enquanto o plantio está ativo |

O DTO de entrada usa talhaoId e culturaId. O DTO de saída tem talhao (TalhaoResponseDTO) e cultura (CulturaResponseDTO), conforme o template; não expõe entidades JPA. A entidade tem referências aos objetos Talhao e Cultura. Não há campo status separado: plantio ativo tem data_colheita nula.

## Relacionamentos

| De | Para | Tipo | No banco | No código | Situação |
|---|---|---|---|---|---|
| Plantio | Talhão | Muitos para um | plantios.talhao_id referencia talhoes(id) | @ManyToOne em Plantio | Implementado |
| Plantio | Cultura | Muitos para um | plantios.cultura_id referencia culturas(id) | @ManyToOne em Plantio | Implementado |

## Migrations

| Versão | Arquivo | O que cria / altera | Situação |
|---|---|---|---|
| V1 | V1__criar_talhoes.sql | Tabela talhoes | Implementada |
| V2 | V2__criar_culturas.sql | Tabela culturas | Implementada |
| V3 | V3__criar_plantios.sql | Tabela plantios com as duas chaves estrangeiras | Implementada |
| V4 | V4__remover_regras_de_negocio_do_banco.sql | Remove constraints CHECK e índice parcial de negócio, mantendo regras somente na aplicação | Implementada |
| V5 | V5__criar_usuarios.sql | Tabela usuarios para autenticação JWT (Carta C4) | Implementada |

## Usuário — implementado (Carta C4)

Tabela: usuarios. Migration: V5__criar_usuarios.sql. Entidade de infraestrutura de segurança, sem relacionamento com as entidades de domínio.

| Coluna | Tipo SQL | Atributo Java | Obrigatório / restrição |
|---|---|---|---|
| id | BIGINT | Long id | Chave primária gerada por identidade |
| username | VARCHAR(100) | String username | NOT NULL e UNIQUE |
| senha_hash | VARCHAR(255) | String senhaHash | NOT NULL; somente hash BCrypt, nunca a senha em texto puro |
| ativo | BOOLEAN | boolean ativo | NOT NULL, padrão TRUE; usuário inativo não autentica |

Não há rota pública de cadastro. O usuário inicial é criado na inicialização por UsuarioInicialConfig a partir de variáveis de ambiente, somente se ainda não existir.

## Regras implementadas no PlantioService

- R1: a soma das áreas dos plantios ativos mais a área do novo plantio não pode ultrapassar a área do talhão. Igualdade é permitida. A verificação e o cadastro ocorrem na mesma transação READ_COMMITTED, com bloqueio PESSIMISTIC_WRITE do talhão antes da soma. A colheita bloqueia primeiro o talhão e depois o plantio para manter a mesma ordem e impedir duplicidade.
- R2: cultura que exige irrigação só pode ser plantada em talhão irrigado.
- R3: previsaoColheita é calculada como dataPlantio + cicloDias e salva no cadastro. A previsão original é preservada na colheita.
- A colheita preenche dataColheita e libera a área ocupada. Impedir segunda colheita, data futura e data anterior ao plantio.

R1 e R2 violadas retornam 400. R3 é um cálculo automático. Referências inexistentes retornam 404. A data de plantio pode ser futura, mas ocupa a área imediatamente; não há agendamento por intervalos.

Essas regras estão implementadas e verificadas pela suíte PlantioApiTest. As validações de campos de Talhão e Cultura não substituem R1–R3.
