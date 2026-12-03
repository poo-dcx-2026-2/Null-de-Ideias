# Sistema de Gestão de Biblioteca/Acervo

Projeto incremental da disciplina de Programação Orientada a Objetos — DCX/CCAE/UFPB, 2026.2.

O sistema implementa, em memória, o contrato definido no pacote contrato para um acervo de filmes.

---
## Equipe

| Nome                        | Matrícula | GitHub |
|-----------------------------|---|---|
| Andrêciele Ferreira Da Cruz | 20250104904 | andreciele |
| Ellen Cristine Da Silva     | 20250114268 | ellensilva15 |
| Mylena Paulino De Lima      | 20250138232 | Mylena-p  |

## Começando

Requisitos: JDK 21 e Maven (no IntelliJ IDEA basta abrir a pasta do projeto).

mvn -B verify      # compila, roda os testes e empacota

mvn -B test        # só os testes

O resultado esperado termina com Failures: 0, Errors: 0 e BUILD SUCCESS. O total de testes aparece no resumo do Maven. A integração contínua (.github/workflows/build.yml) roda mvn -B verify a cada push e a cada pull request.

Para rodar só a suíte dos relatórios:

mvn -B test -Dtest=RelatoriosTest

---
## Como rodar o DemoRelatorios
O DemoRelatorios é o programa de demonstração publicado com a atividade da Aula 1. Ele monta uma biblioteca pela Fabrica e imprime os quatro relatórios.

**1.** Compile o projeto: mvn -B compile.

**2.** No IntelliJ, abra a classe DemoRelatorios e clique em Run ao lado do método main. Pela linha de comando:

java -cp target/classes <pacote.completo>.DemoRelatorios

(troque <pacote.completo> pelo pacote em que o arquivo foi colocado no repositório).

Para o demo ler ou gravar em outra pasta de dados, use -Dbiblioteca.dados=<pasta>.
___

## Onde ficam os dados

* A persistência é feita por Biblioteca.salvar() e Biblioteca.carregar(), que usam a classe ArquivoDeItens.
* O arquivo é itens.txt, dentro da pasta de dados. Cada linha tem os campos codigo;titulo;autoria;categoria;ano, em UTF-8.
* A pasta de dados é dados/, relativa ao diretório em que o programa é executado. Ela pode ser trocada com a propriedade de sistema biblioteca.dados (por exemplo, -Dbiblioteca.dados=/tmp/dados).
* Se itens.txt não existir, carregar() devolve um acervo vazio. salvar() cria a pasta se necessário.
* dados/itens-exemplo.csv é só um arquivo de exemplo e não é lido automaticamente pelo sistema (o formato e o nome são outros). Não o sobrescrevam.
* Só os itens são gravados. Ver as limitações conhecidas.

---
## Relatórios (Entrega 3)

Os quatro relatórios de leitura do RelatorioService estão em RelatoriosEmMemoria, implementados com Streams, sem laços e sem efeitos colaterais. Eles só leem o estado: nenhum altera item, exemplar, usuário ou empréstimo.

 | Método                    | 	O que devolve                                                                                                                                                            |
 |---------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| emprestimosPorCategoria() | 	Mapa da categoria (em minúsculas) para a quantidade de empréstimos, ativos e devolvidos. "Livro" e "livro" somam juntas; categoria sem empréstimo não aparece.           |
| taxaDeOcupacaoDoAcervo()  | 	Exemplares EMPRESTADO divididos pelos exemplares em circulação (todos menos os INDISPONIVEL). Sem exemplares em circulação, 0.0.                                         |
 | itensMaisEmprestados(n)   | 	Os n itens com mais empréstimos, do maior para o menor; empate pelo título, ignorando maiúsculas. n <= 0 lança DadosInvalidosException.                                  |
 | usuariosComAtraso(data)   | 	Usuários com ao menos um empréstimo não devolvido cuja data prevista é anterior a data, cada um uma vez, em ordem de matrícula. data nula lança DadosInvalidosException. |

`RelatorioService.importarItensEmLote(Path arquivo)` lê um CSV em UTF-8, cadastra os itens no acervo e devolve quantos foram importados.

* **Formato:** `codigo;titulo;autoria;categoria;ano`, com cabeçalho opcional. Linhas em branco são ignoradas.
* **Tudo ou nada:** o arquivo inteiro é validado antes de cadastrar qualquer item. Linha mal formada, ano inválido, código ou título vazio, ou código repetido (no arquivo ou no acervo) lança `PersistenciaException` com o número da linha, e nenhum item é cadastrado.
* **Argumento nulo:** `arquivo` nulo lança `DadosInvalidosException`.
___
## Mapa do projeto

```
src/main/java/br/ufpb/dcx/poo/biblioteca/
├── contrato/          ← CONGELADO. Não edite nada aqui.
│   ├── Biblioteca.java              porta de entrada única (Facade): acervo(), usuarios(),
│   │                                emprestimos(), relatorios(), salvar(), carregar()
│   ├── AcervoService.java           itens e exemplares
│   ├── UsuarioService.java          usuários
│   ├── EmprestimoService.java       empréstimos, devoluções e reservas
│   ├── RelatorioService.java        relatórios (Entrega 3)
│   ├── *View.java                   o que as consultas devolvem
│   ├── Status*.java                 estados de exemplar e de empréstimo
│   └── excecoes/                    a hierarquia de erros do sistema
│
├── Fabrica.java       ← devolve uma BibliotecaInicial nova e vazia a cada chamada
│
├── inicial/           ← domínio e serviços
│   ├── Item.java                    item do acervo, seus exemplares (por tombo) e a fila de reservas
│   ├── Exemplar.java                cópia física do item, identificada pelo tombo
│   ├── Usuario.java                 matrícula, nome, ativo, empréstimos, reservas e suspensão por atraso
│   ├── Emprestimo.java              empréstimo com identidade, datas e regra de atraso
│   ├── Reserva.java                 reserva com identidade e posição na fila
│   ├── ClassificacaoIndicativa.java enumeração da classificação indicativa dos filmes
│   ├── AcervoEmMemoria.java         serviço do acervo
│   ├── UsuariosEmMemoria.java       serviço de usuários
│   ├── EmprestimosEmMemoria.java    serviço de empréstimos e reservas
│   ├── RelatoriosEmMemoria.java     relatórios com Streams e importação em lote 
│   └── BibliotecaInicial.java       implementa Biblioteca; une os serviços e chama a persistência
│
├── persistencia/      ← toda a leitura e escrita de arquivo (o domínio não faz E/S)
│   ├── DiretorioDeDados.java        onde ficam os dados (ver "Onde ficam os dados")
│   ├── ArquivoDeItens.java          grava e lê o arquivo de itens, com try-with-resources
│   └── LinhaDeItem.java             uma linha do arquivo de itens
│
└── tela/
    └── TelaDeConsulta.java          exemplo de uso do sistema apenas pela interface Biblioteca

src/test/java/br/ufpb/dcx/poo/biblioteca/   ← testes JUnit 5
├── AcervoTest.java                  acervo: itens, exemplares, buscas, baixa, regressão do `==`
├── ItemTest.java                    lista de exemplares devolvida é imutável
├── UsuarioTest.java                 serviço de usuários: cadastro, duplicidade, ordenação
├── FabricaTest.java                 a Fabrica entrega bibliotecas completas e independentes
├── FacadeEPercistenciaTest.java     consulta por categoria na Facade e salvar/carregar itens
├── EmprestimoDominioTest.java       Emprestimo: prazo, atraso, devolução e view
├── UsuarioDominioTest.java          Usuario: emprestar/devolver, limite, inativo, equals
├── ReservaEFilaDominioTest.java     Reserva e fila: posições, cancelamento, exemplar reservado
└── RegressaoDasRefatoracoesTest.java   identidade final, listas sem vazamento, bibliotecas independentes
├── RelatoriosTest.java              relatórios e importação em lote

dados/                ← itens-exemplo.csv (arquivo de exemplo, não sobrescrever)
docs/                 ← modelo.puml, modelo.png, decisoes.md, devolutiva da Entrega 1
.github/workflows/    ← integração contínua (mvn -B verify)
pom.xml               ← build Maven (JDK 21, JUnit 5)
DECLARACAO-DE-USO-DE-IA.md   ← declaração de uso de ferramentas de IA
```

---

## Contrato Original vs. Extensões Autorais

Para manter a compatibilidade com a suíte de avaliação e organizar a evolução do projeto, a arquitetura separa o **contrato congelado** da disciplina das **extensões autorais** implementadas pela equipe:

### 1. Contrato Original (`br.ufpb.dcx.poo.biblioteca.contrato`)
Pacote imutável que define as interfaces, exceções, enums e *records* obrigatórios do sistema:
* **Acervo (`AcervoService`):** Cadastro de itens, adição e baixa de exemplares, consulta de disponibilidade e buscas por código, título, autoria e categoria.
* **Usuários (`UsuarioService`):** Cadastro, busca por matrícula, listagem geral, desativação e reativação.
* **Circulação (`EmprestimoService`):** Empréstimos, devoluções com cálculo de multa/suspensão, histórico do usuário, reservas em fila e cancelamento de reservas.
* **Relatórios (`RelatorioService`):** Empréstimos por categoria, taxa de ocupação do acervo, itens mais emprestados e usuários com atraso.
* **Persistência (`Biblioteca`):** Operações `salvar()` e `carregar()` expostas pela fachada principal.


### 2. Extensões Autorais da Equipe (`inicial` e `persistencia`)
Implementações internas e mecanismos complementares criados pela equipe para sustentar o contrato e atender às regras de negócio:
* **Persistência em Arquivos Texto (`ArquivoDeBiblioteca`, `ArquivoDeItens` e `DiretorioDeDados`):** Serialização completa de itens, exemplares, usuários, empréstimos e reservas em arquivos separados por ponto e vírgula, com suporte a diretórios isolados para testes (`@TempDir`).
* **Carregamento Atômico e Restauração de Sequências (`BibliotecaInicial`):** Validação integral dos registros e referências em memória temporária antes de atualizar o estado ativo, além da restauração dos contadores de IDs (`E1`, `R1`, etc.) para evitar colisões após recarga.
* **Normalização e Ordenação Localizada (`AcervoEmMemoria` e `UsuariosEmMemoria`):** Buscas insensíveis a maiúsculas/minúsculas e ordenação alfabética adaptada ao português (`Collator` `pt-BR`).
* **Controle Automático de Penalidades (`Usuario` e `EmprestimosEmMemoria`):** Aplicação automática de suspensão por atraso na devolução e bloqueio de desativação para usuários com empréstimos ou reservas ativas.

---

## Decisões de modelagem e justificativa das coleções

A identidade de cada entidade é definida na construção e não muda depois: Item.codigo, Exemplar.tombo e Usuario.matricula são campos final, sem setter. Assim, uma chave que já está guardada em um Map não pode ser trocada por fora. O nome do usuário pode mudar (para permitir nome social), e o estado de ativo só muda por método próprio (setAtivo). A quantidade de empréstimos ativos de um usuário é calculada a partir da lista de empréstimos (emprestimosAtivos()), em vez de ser um contador separado.

| Estrutura                          | Onde                | Uso                                                                                                                                                                                               | Justificativa                                                                                                                                                                                                                                                                                                                                                                                 |
|------------------------------------|---------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `Map<String, Item>` (`HashMap`)    | `AcervoEmMemoria`   | Itens do acervo, com o código como chave                                                                                                                                                          | `buscarItem` e a checagem de código repetido precisam achar o item pelo código sem percorrer a lista inteira. O `HashMap` não guarda a ordem de cadastro; a ordenação por título é feita em `listarItens`.                                                                                                                                                                                        |
| `Map<String, Exemplar>` (`HashMap`) | `Item`              | Exemplares que pertencem a um item, com o tombo como chave                                                                                                                                        | Continua representando a composição item–exemplar: o exemplar só existe ligado a um item. Com o mapa, buscarExemplar e exemplarComTombo (usados por baixarExemplar, emprestar, devolver e pela checagem de tombo repetido) acham o exemplar pelo tombo sem percorrer uma lista. O HashMap não guarda a ordem de cadastro, então a ordem vem da ordenação por tombo feita em listarExemplares. |
| `Map<String, Usuario>` (`LinkedHashMap`) | `UsuariosEmMemoria` | Usuários, com a matrícula como chave                                                                                                                                                              | Buscar por matrícula e checar matrícula repetida são operações diretas. Elimina as duas listas paralelas que existiam (matrículas e nomes) e mantém matrícula e nome no mesmo objeto.                                                                                                                                                                                                         |
| `List<Emprestimo>` (`ArrayList`)       | 	Usuario	           | Histórico de empréstimos do usuário, ativos e devolvidos	| Os empréstimos têm ordem de criação e são sempre percorridos por completo (limite, atraso, devolução). Os relatórios partem dessa lista.                                                                                                                                                                                                                                                      |
|`List<Reserva>` (`ArrayList`)| 	Item	              | Fila de espera do item	 | A política é FIFO e a posição na fila depende da ordem da lista. |

Nenhuma coleção interna é devolvida a quem chama. Item.getExemplares() devolve uma cópia imutável (List.copyOf), Usuario.getEmprestimos() e getReservas() devolvem listas não modificáveis, e as consultas dos serviços devolvem ItemView, ExemplarView, UsuarioView e as demais views do contrato, e não as entidades. Assim, o estado do domínio não vaza e só muda pelas operações que aplicam as regras.

---

## Relato do defeito

**Defeito:** o método `localizar` (`AcervoEmMemoria`) comparava o código do item com `==`, que compara objetos e não conteúdo. Um código com o mesmo texto, mas vindo de outro objeto `String`, não era reconhecido: `buscarItem` não achava o item e `cadastrarItem` aceitava código repetido. Os testes iniciais passavam porque usavam literais, que o Java reaproveita como o mesmo objeto. O defeito já estava no código inicial (commit `32463b5`).

**Como foi reproduzido:** cadastrando o item `"L1"` e buscando com `new String("L1")`.

**Como foi encontrado:** Durante a análise e os testes do método `localizar`, foi identificado que a comparação dos códigos utilizava `==`, causando falhas quando o código pesquisado era uma String com o mesmo conteúdo, mas com uma referência de memória diferente.

**Correção:** commit `94613dc` (05/10/2026, Andrêciele), que trocou `==` por `.equals(...)`.

**Teste de regressão:** `buscarItemComCodigoMontadoEmTempoDeExecucao`, em `AcervoTest`, adicionado depois da correção (commit `7e92820`, 30/10/2026, Mylena) e ampliado para também verificar que um segundo cadastro com o mesmo código lança `RecursoDuplicadoException`.

--- 

## As duas regras

**1. O pacote `contrato` é congelado.** Não renomeie, não altere assinaturas, não acrescente nem remova métodos. Os testes de correção são escritos contra esses tipos: se você mudar qualquer coisa ali, eles não compilam e a entrega não pode ser avaliada.

**2. `Fabrica.novaBiblioteca()` precisa continuar funcionando.** É por esse método que os testes obtêm o seu sistema. Você vai trocar o que ele devolve — não troque o nome, o pacote nem a assinatura. Cada chamada precisa devolver uma instância nova e independente.

Fora isso, **tudo é seu**. O pacote `inicial` não é modelo: é matéria-prima. Você pode reescrevê-lo inteiro.

---

## O que já funciona e o que falta

| Serviço | Situação |
|---|---|
| `AcervoService` | `cadastrarItem`, `buscarItem` e `listarItens` funcionam para os casos simples. O resto é seu. |
| `UsuarioService` | `cadastrarUsuario`, `buscarUsuario` e `listarUsuarios` funcionam. `desativar`/`reativar` são da Entrega 2. |
| `EmprestimoService` | Esqueleto. Entrega 2. |
| `RelatorioService` | Esqueleto. Entrega 3. |
| `Biblioteca.salvar/carregar` | Esqueleto. Entrega 2. |

Métodos ainda não implementados lançam `UnsupportedOperationException` com a indicação da entrega. Cada mensagem diz o que fazer.

---

## Limitações conhecidas

* A persistência só guarda os itens. salvar() grava código, título, autoria, categoria e ano. Exemplares (e seus status), usuários, empréstimos, reservas e os contadores de identificadores não são gravados, e carregar() não os recupera.
* carregar() substitui o acervo. O novo acervo vem só com os itens do arquivo, sem exemplares, enquanto os empréstimos continuam nos usuários, que apontam para os itens e exemplares antigos. Depois de um carregar() numa biblioteca que já tinha empréstimos, os relatórios podem ficar inconsistentes entre si (por exemplo, taxaDeOcupacaoDoAcervo lê o acervo novo, e os relatórios de empréstimos leem os empréstimos antigos). O uso previsto é carregar em uma biblioteca recém-criada.
* Formato do arquivo sem escape. Como o separador é ;, um título, uma autoria ou uma categoria que contenha ; corrompe a linha.
* `importarItensEmLote` não trata escape: um `;` dentro de um campo corrompe a linha. Ele só cadastra itens, sem exemplares. Identificadores reiniciam. Os ids de empréstimo (E1, E2...) e de reserva (R1...) voltam a zero a cada execução, porque não são persistidos.
* Sem concorrência. As coleções são HashMap e ArrayList comuns, sem sincronização. O sistema não é seguro para uso por várias threads.
* Validação incompleta no cadastro. cadastrarItem valida código e título, mas não a categoria, a autoria nem o ano. Os relatórios ignoram itens com categoria null em emprestimosPorCategoria.
* Desempate dos relatórios sem acentuação. itensMaisEmprestados desempata com String.CASE_INSENSITIVE_ORDER, que ignora maiúsculas mas não aplica regras de acentuação; títulos acentuados podem ficar em posição diferente da de listarItens(), que usa Collator. A ordem por matrícula em usuariosComAtraso é lexicográfica.
* Interface de uso mínima. A TelaDeConsulta só lista itens por categoria, no console.
* Documentação do modelo. docs/modelo.png é uma imagem gerada do modelo.puml; deve ser regenerada sempre que o .puml mudar.
---

## Extensão autoral

* Acervo escolhido: Filmes

    * Regras de negócio própria

          1.Classificação indicativa: Cada filme tem uma classificação etária.
    * 
          2.Penalidade por atraso: Se o filme é devolvido depois da data prevista (prazo de 14 dias), o usuário fica suspenso por um número de dias proporcional ao atraso. Durante a suspensão, ele não consegue emprestar.
    * 
          3.Lista de espera: Quando todos os exemplares de um filme estão emprestados, o usuário entra em uma fila daquele filme. Ao devolver, o exemplar fica reservado para o primeiro da fila. 
    * 
          4.Filmes indisponíveis: Um exemplar baixado (perdido, danificado ou retirado) passa a INDISPONIVEL e não pode mais ser emprestado. O filme continua no acervo, mas conta como sem cópia disponível.
    * 
          5.Limite de empréstimos: o sistema impede que o usuário tenha mais empréstimos ativos do que o limite permitido. 

---

## Uso de ferramentas de IA

O uso é permitido como apoio, desde que declarado em [`DECLARACAO-DE-USO-DE-IA.md`](DECLARACAO-DE-USO-DE-IA.md). Você continua responsável por explicar, testar e adaptar todo o código entregue — inclusive em uma alteração feita presencialmente, sem consulta, na defesa da Entrega 3.

---