## Dicisões: Regras de Negócio Adicionais

Além das regras de negócio obrigatórias da Entrega 2, o sistema que gerencia uma biblioteca contém algumas outras regras de negócio. Estas regras foram decididas pela equipe e visam proporcionar um controle mais completo do acervo de filmes, bem como um controle mais organizado de empréstimos, reservas e disponibilidade.


## Regras autorais:

### **Classificação Indicativa**

**Contexto:** Cada filme possui uma classificação indicativa que determina a idade mínima recomendada para assisti-lo. O sistema precisa verificar se a idade do usuário permite o empréstimo do filme. Essa verificação também é necessária nas reservas, pois não faria sentido permitir que um usuário reservasse um filme cuja classificação não corresponde à sua idade.

**Decisão:** A classificação indicativa foi representada pelo enum ClassificacaoIndicativa, que possui as opções LIVRE, SEIS, DEZ, DOZE, QUARTOZE, DEZESSEIS e DEZOITO. Cada opção possui uma idade mínima. O método permiteIdade(int idadeUsuario) verifica se a idade do usuário atende à classificação.

A classe Item mantém o atributo classificacaoIndicativa e disponibiliza os métodos getClassificacaoIndicativa() e setClassificacaoIndicativa(ClassificacaoIndicativa classificacaoIndicativa).

A idade do usuário é calculada na classe Usuario, por meio de getIdade(LocalDate data), utilizando sua data de nascimento, armazenada pelo método setDataDeNascimento(LocalDate dataDeNascimento).

A verificação acontece em dois pontos:

Exemplar.podeSerEmprestadoA(Usuario usuario, LocalDate data): verifica se a idade do usuário permite emprestar o exemplar.

Item.poderSerReservado(Usuario usuario, LocalDate dataReserva): verifica se o usuário atende à classificação indicativa antes de realizar uma reserva.

**Alternativa rejeitada:** Armazenar a classificação indicativa diretamente no exemplar. Isso faria com que cópias do mesmo filme pudessem apresentar classificações diferentes, embora pertençam ao mesmo item. Também seria possível colocar toda a verificação diretamente em EmprestimosEmMemoria, mas isso concentraria no serviço uma regra que depende de informações pertencentes ao item e ao usuário.

**Consequência:** A classificação fica associada ao filme, e não às suas cópias físicas. A verificação pode ser reutilizada tanto no empréstimo quanto na reserva. Uma observação da implementação atual é que o construtor de Item não recebe a classificação indicativa; ela é definida separadamente pelo método setClassificacaoIndicativa().


### **Penalidade por Atraso (Suspensão)**

**Contexto:** Os empréstimos possuem prazo de devolução de 14 dias, definido pela constante EmprestimoService.PRAZO_EM_DIAS. Quando o usuário devolve um exemplar depois da data prevista, precisa receber uma penalidade proporcional ao atraso. Também é necessário impedir novos empréstimos durante o período de suspensão.

**Decisão:** O cálculo do prazo e do atraso fica na classe Emprestimo. O construtor Emprestimo(String id, Usuario usuario, Exemplar exemplar, LocalDate dataDoEmprestimo) calcula automaticamente a data prevista por meio de dataDoEmprestimo.plusDays(EmprestimoService.PRAZO_EM_DIAS).

Os métodos estaAtrasadoEm(LocalDate data) e diasDeAtrasoEm(LocalDate hoje) verificam se o empréstimo está atrasado e calculam a quantidade de dias de atraso.

A suspensão é controlada na classe Usuario, por meio do atributo dataFimSuspensao e dos métodos:

estaSuspenso(LocalDate data): verifica se a data consultada está dentro do período de suspensão.

aplicarSuspensao(long diasAtraso, LocalDate data): define o fim da suspensão com base na quantidade de dias de atraso.

devolver(String tombo, LocalDate data): calcula o atraso e aplica a suspensão quando necessário.

emprestar(String id, Exemplar exemplar, LocalDate data): verifica se o usuário está suspenso antes de permitir um novo empréstimo.

**Alternativa rejeitada:** Utilizar o atributo ativo para representar também a suspensão. Esse atributo já representa a situação cadastral do usuário, ou seja, se ele está ativo ou inativo. Misturar os dois estados poderia provocar confusão entre um usuário desativado e um usuário temporariamente suspenso.

**Consequência:** O estado cadastral e a penalidade ficam separados. O usuário pode continuar cadastrado e ativo, mas temporariamente impedido de emprestar. A suspensão é calculada utilizando a data informada na devolução, permitindo que as operações sejam verificadas com datas explícitas, sem depender diretamente da data atual da máquina.


### **Lista de Espera e Reserva de Filmes**

**Contexto:** Quando todos os exemplares de um filme estão emprestados, outros usuários podem ter interesse em adquiri-lo por empréstimo. Para evitar que os usuários disputem o mesmo exemplar quando ele for devolvido, é necessário organizar uma fila de espera. A ordem de atendimento deve respeitar FIFO (First In, First Out), garantindo que o primeiro usuário a reservar seja o primeiro a receber o exemplar.

**Decisão:** A fila de reservas foi implementada na classe Item, utilizando uma lista de objetos Reserva.

O método reservar(String id, Usuario usuario, LocalDate data) verifica se o usuário está ativo, se não existem exemplares disponíveis, se ele já possui uma reserva para o mesmo item e se atende à classificação indicativa. Se as condições forem atendidas, cria uma nova reserva e a adiciona ao final da lista.

Os métodos responsáveis pela organização da fila são:

proximaDaFila(): retorna a primeira reserva da lista.

removerPrimeiraDaFila(): remove a primeira reserva e reorganiza as posições.

reordenarFila(): atualiza a posição de cada reserva depois de uma remoção.

cancelarReserva(Usuario usuario): remove a reserva do usuário e reorganiza a fila.

tamanhoDaFila(): informa a quantidade de reservas.

listarReservas(): converte as reservas em objetos ReservaView para consulta.

Na classe Reserva, o método atualizarPosicao(int novaPosicao) atualiza a posição do usuário, enquanto pertenceAoUsuario(String matricula) identifica a quem pertence a reserva.

A coordenação dessas operações fica em EmprestimosEmMemoria:

reservar(String codigoDoItem, String matricula, LocalDate data): localiza o item e o usuário e solicita a criação da reserva.

listarReservas(String codigoDoItem): consulta as reservas do item.

cancelarReserva(String idDaReserva): localiza e cancela uma reserva pelo identificador.

devolver(String tombo, LocalDate data): após a devolução, verifica se existe fila pendente e marca o exemplar como reservado.

No momento do empréstimo, EmprestimosEmMemoria.emprestar(String tombo, String matricula, LocalDate data) verifica se o usuário é o primeiro da fila. Se for, remove a reserva atendida por meio de Item.removerPrimeiraDaFila() e também remove a reserva do cadastro do usuário.

A autorização do empréstimo é verificada por Exemplar.podeSerEmprestadoA(Usuario usuario, LocalDate data), que permite utilizar um exemplar reservado somente ao primeiro usuário da fila.

**Alternativa rejeitada:** Permitir que qualquer usuário empreste o exemplar assim que ele for devolvido, independentemente da existência de reservas. Outra alternativa rejeitada seria manter a fila somente no serviço de empréstimos, deixando a classe Item sem conhecimento das reservas associadas a ela.

**Consequência:** A ordem de atendimento fica centralizada no item, evitando que um usuário passe à frente de outro. A remoção de uma reserva atualiza as posições dos demais usuários. Quando o exemplar é devolvido, ele pode ficar reservado para o próximo usuário da fila, respeitando a política FIFO.

### **Controle de Filmes e Exemplares Indisponíveis**

**Contexto:** Um filme pode possuir vários exemplares, e cada exemplar possui um tombo e um status individual. Quando uma cópia é perdida, danificada ou retirada do acervo, ela não deve continuar disponível para empréstimos. Entretanto, a retirada de uma cópia não deve excluir o filme do catálogo, pois outras cópias podem continuar existindo ou o registro pode ser mantido para consulta.

**Decisão:** O status de cada exemplar é representado pelo enum StatusExemplar, que diferencia situações como DISPONIVEL, EMPRESTADO, RESERVADO e INDISPONIVEL.

A classe Exemplar mantém seu próprio atributo status e disponibiliza os métodos:

getStatus(): consulta o status atual.

isDisponivel(): verifica se o exemplar está disponível.

marcarComoEmprestado(): altera o status para emprestado.

marcarComoDisponivel(): altera o status para disponível.

marcarComoReservado(): altera o status para reservado.

baixar(): altera o status para indisponível, impedindo a baixa de exemplares emprestados ou que já estejam indisponíveis.

A operação pública de baixa é coordenada por AcervoEmMemoria.baixarExemplar(String tombo), que localiza o exemplar pelo tombo e solicita sua baixa.

A classe Item mantém os exemplares associados ao filme e disponibiliza os métodos exemplares() e exemplaresDisponiveis(), permitindo consultar a quantidade total e a quantidade de exemplares disponíveis.

**Alternativa rejeitada:** Excluir o filme do acervo quando um exemplar é baixado ou excluir diretamente o exemplar da coleção. Isso faria com que o sistema perdesse o registro da cópia retirada e poderia remover informações do filme mesmo quando ainda existissem outros exemplares.

**Consequência:** A baixa altera somente o status do exemplar. O item permanece cadastrado no acervo, e sua quantidade de exemplares disponíveis é atualizada conforme o estado das cópias. Dessa forma, é possível consultar o filme mesmo quando não há exemplares disponíveis para empréstimo.

## Regras do contrato :

### **Limite de Empréstimos por Usuário**

Contexto: O sistema precisa impedir que um usuário mantenha uma quantidade ilimitada de empréstimos ativos. O contrato estabelece o limite de três empréstimos por usuário. Para isso, é necessário contabilizar apenas os empréstimos que ainda não foram devolvidos.

**Decisão:** O limite é definido pela constante EmprestimoService.LIMITE_DE_EMPRESTIMOS = 3.

A classe Usuario possui o método emprestimosAtivos(), que percorre seus empréstimos e contabiliza aqueles para os quais Emprestimo.estaAtivo() retorna verdadeiro.

Antes de criar um novo empréstimo, Usuario.emprestar(String id, Exemplar exemplar, LocalDate data) verifica se a quantidade de empréstimos ativos já atingiu o limite. Caso tenha atingido, lança LimiteDeEmprestimosExcedidoException.

A operação é iniciada pelo método EmprestimosEmMemoria.emprestar(String tombo, String matricula, LocalDate data), que localiza o usuário e o exemplar e delega a criação do empréstimo à classe Usuario.

**Alternativa rejeitada:** Armazenar um contador independente de empréstimos ativos no usuário e atualizá-lo manualmente a cada empréstimo e devolução. Essa alternativa exigiria manter dois estados sincronizados: a lista de empréstimos e o contador. Uma falha em alguma operação poderia produzir uma quantidade incorreta.

**Consequência:** A quantidade de empréstimos ativos é calculada a partir dos próprios empréstimos registrados. Isso evita manter um contador duplicado e garante que empréstimos devolvidos não sejam considerados no limite.

### **Prazo de Devolução e Controle de Atrasos**
**Contexto:** Todo empréstimo possui uma data de realização e uma data prevista de devolução. O sistema precisa calcular essa data automaticamente e identificar empréstimos que ultrapassaram o prazo. Também é importante diferenciar empréstimos ativos, devolvidos e atrasados.

**Decisão:** A constante EmprestimoService.PRAZO_EM_DIAS = 14 define o prazo de devolução.

Na classe Emprestimo, o construtor calcula a data prevista, enquanto os métodos estaAtivo(), estaAtrasadoEm(LocalDate data) e diasDeAtrasoEm(LocalDate hoje) determinam a situação do empréstimo.

O método registrarDevolucao(LocalDate data) registra a data de devolução e impede que ela seja anterior à data do empréstimo.

Para disponibilizar essas informações, Emprestimo.paraView(LocalDate hoje) converte o empréstimo em EmprestimoView, identificando seu status como ATIVO, ATRASADO ou DEVOLVIDO.

A consulta dos empréstimos atrasados é realizada por EmprestimosEmMemoria.listarAtrasados(LocalDate data), que percorre os usuários e seus empréstimos e retorna aqueles que atendem à condição de atraso.

**Alternativa rejeitada:** Armazenar o status de atraso como um atributo independente e atualizá-lo manualmente. Como o atraso depende da data consultada, esse atributo poderia ficar desatualizado, principalmente quando o tempo passa sem que o empréstimo seja alterado.

**Consequência:** O atraso é calculado com base na data prevista e na data consultada, sem necessidade de armazenar um estado adicional. O empréstimo somente é considerado atrasado quando a data consultada é posterior à data prevista. No próprio dia previsto, ainda não existe atraso.


### Justificativa
Estas regras de negócio adicionais completam as regras obrigatórias do sistema. Elas são decisões autorais da equipe e visam melhorar o controle do acervo, assim como assegurar que as reservas serão organizadas, e criar critérios mais precisos para o uso dos serviços da biblioteca.

### Decisões da Entrega 3: relatórios com Streams
Os quatro relatórios de leitura do RelatorioService (emprestimosPorCategoria, taxaDeOcupacaoDoAcervo, itensMaisEmprestados e usuariosComAtraso) foram implementados em RelatoriosEmMemoria com Streams. Nenhum deles usa laço, então não há exceção a justificar. Cada decisão abaixo segue o formato: contexto, decisão, alternativa rejeitada e consequência.

### **1. Como os relatórios enxergam os dados**

**Contexto:** Antes da Entrega 3, RelatoriosEmMemoria não tinha referência a nada: era um esqueleto sem campos. Os relatórios precisam percorrer usuários, empréstimos, itens e exemplares. Além disso, BibliotecaInicial.carregar() substitui a instância de AcervoEmMemoria, então uma referência guardada diretamente ficaria apontando para um acervo velho.

**Decisão:** A classe recebe no construtor um Supplier<AcervoEmMemoria> e o UsuariosEmMemoria, do mesmo jeito que EmprestimosEmMemoria já faz. Para o acervo ser percorrido sem copiar nada, foi criado o método todosOsItens() em AcervoEmMemoria, com visibilidade de pacote. Todos os relatórios partem de uma única origem: usuarios.todos() para empréstimos e todosOsItens() para exemplares.

**Alternativa rejeitada:** Chamar listarItens() e listarEmprestimosDoUsuario() pelas interfaces públicas. Elas devolvem views (records) sem o vínculo com Exemplar e Item, o que obrigaria a fazer buscas por código dentro dos pipelines, além de ordenar e montar listas à toa. Também foi rejeitado guardar o acervo em um campo final, por causa do carregar().

**Consequência:** Os relatórios ficam acoplados às classes do pacote inicial, o que é aceitável porque fazem parte da mesma implementação e o pacote contrato não foi tocado. Como o acervo vem do Supplier, o relatório sempre lê o estado atual, inclusive depois de carregar(). Os métodos só leem: nenhum chama emprestar, devolver, baixar ou qualquer setter.


### **2. emprestimosPorCategoria: Streams com groupingBy e counting**

**Contexto:** O relatório conta empréstimos (ativos e devolvidos) por categoria. Categorias que só diferem em maiúsculas ("Livro" e "livro") devem somar juntas, e categoria sem empréstimo não pode aparecer.

**Decisão:** O pipeline é: todos os empréstimos, a categoria do item de cada um, descarte das categorias nulas, conversão para minúsculas e groupingBy(categoria, TreeMap::new, counting()). Cada passo fica em uma linha. O resultado vem da operação terminal collect, sem lista ou contador externo. Categoria sem empréstimo não aparece porque o agrupamento nasce dos empréstimos, não do cadastro de itens. O TreeMap deixa a saída em ordem alfabética, o que torna o relatório previsível ao imprimir.

**Alternativa rejeitada:** Um laço duplo (usuários e empréstimos) com um Map<String, Long> e merge. Funciona, mas mistura em um só bloco a travessia, a normalização e a contagem, e muta um mapa de fora. O groupingBy com counting nomeia exatamente essa intenção.

**Consequência:** A normalização usa toLowerCase(Locale.ROOT), para não depender do idioma da máquina. Itens cadastrados com categoria null (o acervo não valida esse campo) são ignorados em vez de derrubar o relatório com NullPointerException. Esse comportamento é uma escolha nossa, já que o enunciado não trata o caso.


### **3. taxaDeOcupacaoDoAcervo: Streams com filter e count**

**Contexto:** A taxa é a razão entre exemplares EMPRESTADO e exemplares em circulação, isto é, todos menos os INDISPONIVEL. Sem exemplares em circulação, o resultado é 0.0 (evita divisão por zero). Exemplares RESERVADO contam na circulação, mas não como emprestados.

**Decisão:** Um primeiro pipeline (flatMap dos exemplares de cada item e filter que descarta INDISPONIVEL) produz a lista dos exemplares em circulação. Um segundo pipeline sobre essa lista conta os EMPRESTADO. A divisão acontece no return, com a guarda para lista vazia.

**Alternativa rejeitada:** Um único laço com dois contadores (emprestados e emCirculacao) alterados dentro do corpo, ou um forEach somando em variável externa, que é efeito colateral e não é permitido nesta entrega. Também foi descartado repetir a travessia completa do acervo duas vezes: o primeiro pipeline é materializado uma vez e reaproveitado.

**Consequência:** A lógica de "o que é circulação" fica em um único filter legível. O custo é percorrer a lista de circulação duas vezes, o que é irrelevante para o tamanho dos dados do sistema e mais claro do que um acumulador manual.


### **4. itensMaisEmprestados: Streams com groupingBy, sorted e limit**

**Contexto:** O relatório devolve os n itens com mais empréstimos (ativos e devolvidos), do maior para o menor. Empate se resolve pelo título em ordem alfabética, ignorando maiúsculas. Itens sem empréstimo não aparecem. Havendo menos de n, devolve os que houver. n <= 0 é inválido.

**Decisão:** Primeiro valida-se n <= 0 e lança-se DadosInvalidosException, antes de qualquer trabalho. Depois, uma contagem por item (groupingBy do Item de cada empréstimo com counting) e um pipeline de quatro linhas: sorted com um comparador nomeado, limit(n), map para paraView() e toList(). O comparador é uma constante da classe, MAIS_EMPRESTADOS_PRIMEIRO, composta por contagem decrescente, depois título com String.CASE_INSENSITIVE_ORDER, depois código do item como último critério. Com isso o pipeline principal se lê como uma frase.

**Alternativa rejeitada:** Ordenar uma lista de ItemView com um comparador escrito como lambda de várias linhas dentro do sorted, ou manter um contador por item dentro de um laço. A primeira deixa o pipeline longo e difícil de ler; a segunda reintroduz mutação de estado externo. Também foi rejeitado usar o Collator do listarItens() para o desempate, porque o enunciado pede "ignorando maiúsculas", e não regras de acentuação.

**Consequência:** A visão (ItemView) é criada só para os itens que entram no resultado, no momento da consulta, então reflete exemplares e disponibilidade atuais. O critério final por código garante ordem determinística mesmo com dois títulos idênticos. Limitação conhecida: CASE_INSENSITIVE_ORDER compara caractere a caractere, então títulos acentuados podem ficar em posição diferente da que o Collator de listarItens() daria. O agrupamento por Item usa identidade de objeto, o que é correto porque o acervo mantém uma única instância de Item por código.


### **5. usuariosComAtraso: Streams com filter, anyMatch e sorted**

**Contexto:** O relatório lista usuários com pelo menos um empréstimo não devolvido cuja data prevista é anterior à data consultada. No próprio dia previsto ainda não há atraso, igual a listarAtrasados. Cada usuário aparece uma vez, em ordem de matrícula. data nula é inválida.

**Decisão:** Valida-se data == null primeiro. O pipeline é: usuários, filter com anyMatch(emprestimo -> emprestimo.estaAtrasadoEm(data)), sorted por matrícula, map para paraView() e toList(). Usar anyMatch dentro do filter garante que cada usuário aparece uma vez, mesmo com vários empréstimos atrasados, sem precisar de distinct(). A regra de atraso vem de Emprestimo.estaAtrasadoEm, a mesma usada por listarAtrasados, então a fronteira do dia previsto é idêntica nas duas operações.

**Alternativa rejeitada:** Reaproveitar emprestimos().listarAtrasados(data), extrair a matrícula de cada EmprestimoView, aplicar distinct() e buscar cada usuário por buscarUsuario (que lança exceção verificada). Isso acopla o relatório a outro serviço e obriga a tratar uma exceção que nunca deveria ocorrer dentro de um lambda. Um laço com uma lista de "já adicionados" também foi descartado por ser estado externo.

**Consequência:** O UsuarioView devolvido reflete o estado no momento da consulta. A ordenação é pela matrícula como String, conforme o enunciado ("em ordem de matrícula"). Se no futuro as matrículas deixarem de ter tamanho fixo, a ordem lexicográfica pode diferir da numérica.


### **6. Validação antes de qualquer leitura**

**Contexto:** O enunciado manda que argumentos inválidos (n <= 0 em itensMaisEmprestados e data nula em usuariosComAtraso) resultem em DadosInvalidosException, antes de qualquer alteração de estado.

**Decisão:** A validação é a primeira instrução de cada método, antes de abrir qualquer Stream, usando a mesma DadosInvalidosException (não verificada) que o restante do sistema já usa para entradas inválidas.

**Alternativa rejeitada:** Deixar a falha acontecer naturalmente (por exemplo, NullPointerException dentro do filter, ou limit(-1) lançando IllegalArgumentException). Isso vaza exceções que não fazem parte do contrato.

**Consequência:** O comportamento nos casos inválidos é o mesmo em todos os relatórios e aparece em um lugar fácil de testar.


**7. importarItensEmLote é tudo ou nada**

**Contexto:** O método está no contrato congelado e devolve um `int`. O contrato não diz o que fazer com linhas inválidas ou códigos repetidos.

**Decisão:** O arquivo é lido e validado dentro do próprio método, em duas fases. Na primeira, cada linha é conferida (cinco campos separados por `;`, código e título preenchidos, ano numérico, código sem repetição no arquivo nem no acervo) sem tocar no acervo. O cabeçalho (`codigo;titulo;...`) e as linhas em branco são ignorados. Na segunda fase, os itens são cadastrados com `cadastrarItem` e a quantidade é devolvida. Qualquer problema lança `PersistenciaException` com o número da linha. `arquivo` nulo lança `DadosInvalidosException`.

**Alternativa rejeitada:** Pular as linhas ruins e devolver só quantas deram certo. O `int` devolvido não diz quais foram recusadas, então o erro passaria em silêncio. Cadastrar linha a linha e parar no primeiro erro também foi descartado, porque deixaria o acervo com metade do lote.

**Consequência:** Se não houve exceção, todos os itens do arquivo entraram. Reimportar um arquivo cujos códigos já estão no acervo é recusado. O formato não tem escape: um `;` dentro de um campo corrompe a linha.