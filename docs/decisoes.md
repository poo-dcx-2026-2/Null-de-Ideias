## Dicisões: Regras de Negócio Adicionais

Além das regras de negócio obrigatórias da Entrega 2, o sistema que gerencia uma biblioteca contém algumas outras regras de negócio. Estas regras foram decididas pela equipe e visam proporcionar um controle mais completo do acervo de filmes, bem como um controle mais organizado de empréstimos, reservas e disponibilidade.


## Regras autorais:

### Classificação Indicativa 

Para cada filme no sistema há uma classificação indicativa. Esta classificação indica a faixa etária mínima recomendável para quem assistir ao filme.
Esta informação é usada pelos mecanismos de elegibilidade de empréstimo para evitar que usuários possam emprestar filmes com classificação indicativa maior do que a faixa etária que lhes é permitida.



### Penalidade por Atraso (Suspensão) 

Os filmes emprestados devem ser devolvidos em até 14 dias.
Se um usuário devolver o filme após esse prazo, ele sofrerá uma penalidade. A penalidade será proporcional ao número de dias em atraso e será imposta na forma de uma suspensão.
Enquanto estiver em suspenso, não poderá fazer novos empréstimos. Quando terminar a pena, volta a poder fazer empréstimos.



### Lista de Espera e Reserva de Filmes 

Se todos os exemplares de um certo filme estiverem emprestados, os usuários que quiserem emprestar o filme podem fazer uma reserva e entrarem em uma fila de espera.
As reservas seguem a política FIFO (First In, First Out). Isso significa que o primeiro usuário a colocar-se na fila é o primeiro a ser atendido.
Quando algum exemplar é devolvido, ele está reservado para o primeiro da fila e nenhum outro usuário pode emprestar o filme antes dele.
Assim que este usuário é atendido, o próximo usuário entra para a primeira posição da fila.



### Controle de Filmes e Exemplares Indisponíveis 

Se um exemplar for baixado do acervo, por exemplo, porque foi perdido, danificado ou retirado, então seu status muda para INDISPONIVEL.
Este exemplar não pode ser usado para novos empréstimos.
O filme continua no acervo mesmo se todos os exemplares estiverem indisponíveis. Neste caso, o acervo contém o filme, mas não há cópias disponíveis para empréstimo.


## Regras do contrato :
 
### Limite de Empréstimos por Usuário 

O sistema impõe um limite máximo de empréstimos ativos por usuário.
limite de emprestimos por usuario (3)
A cada vez que um usuário tentar fazer um empréstimo, o sistema verifica quantos empréstimos ativos ele tem.
Se o número de empréstimos permitidos já tiver sido atingido, o sistema bloqueia a operação e informa que o usuário não pode fazer mais empréstimos até que pelo menos um dos exemplares emprestados seja devolvido.



### Prazo de Devolução e Controle de Atrasos 
Todo empréstimo realizado no sistema possui um prazo limite de devolução de 14 dias corridos, contados a partir do dia em que a operação foi efetuada.
No momento da realização do empréstimo, o sistema calcula e registra automaticamente a data prevista de devolução.
Se a devolução não ocorrer dentro do prazo estipulado, o empréstimo passa ao status de atrasado. A partir desse momento, o usuário fica impedido de realizar novos empréstimos até a regularização do exemplar e o cumprimento da penalidade de suspensão correspondente.



### Justificativa
Estas regras de negócio adicionais completam as regras obrigatórias do sistema. Elas são decisões autorais da equipe e visam melhorar o controle do acervo, assim como assegurar que as reservas serão organizadas, e criar critérios mais precisos para o uso dos serviços da biblioteca.

### Decisões da Entrega 3: relatórios com Streams
Os quatro relatórios de leitura do RelatorioService (emprestimosPorCategoria, taxaDeOcupacaoDoAcervo, itensMaisEmprestados e usuariosComAtraso) foram implementados em RelatoriosEmMemoria com Streams. Nenhum deles usa laço, então não há exceção a justificar. Cada decisão abaixo segue o formato: contexto, decisão, alternativa rejeitada e consequência.

**1. Como os relatórios enxergam os dados**

**Contexto:** Antes da Entrega 3, RelatoriosEmMemoria não tinha referência a nada: era um esqueleto sem campos. Os relatórios precisam percorrer usuários, empréstimos, itens e exemplares. Além disso, BibliotecaInicial.carregar() substitui a instância de AcervoEmMemoria, então uma referência guardada diretamente ficaria apontando para um acervo velho.

**Decisão:** A classe recebe no construtor um Supplier<AcervoEmMemoria> e o UsuariosEmMemoria, do mesmo jeito que EmprestimosEmMemoria já faz. Para o acervo ser percorrido sem copiar nada, foi criado o método todosOsItens() em AcervoEmMemoria, com visibilidade de pacote. Todos os relatórios partem de uma única origem: usuarios.todos() para empréstimos e todosOsItens() para exemplares.

**Alternativa rejeitada:** Chamar listarItens() e listarEmprestimosDoUsuario() pelas interfaces públicas. Elas devolvem views (records) sem o vínculo com Exemplar e Item, o que obrigaria a fazer buscas por código dentro dos pipelines, além de ordenar e montar listas à toa. Também foi rejeitado guardar o acervo em um campo final, por causa do carregar().

**Consequência:** Os relatórios ficam acoplados às classes do pacote inicial, o que é aceitável porque fazem parte da mesma implementação e o pacote contrato não foi tocado. Como o acervo vem do Supplier, o relatório sempre lê o estado atual, inclusive depois de carregar(). Os métodos só leem: nenhum chama emprestar, devolver, baixar ou qualquer setter.


**2. emprestimosPorCategoria: Streams com groupingBy e counting**

**Contexto:** O relatório conta empréstimos (ativos e devolvidos) por categoria. Categorias que só diferem em maiúsculas ("Livro" e "livro") devem somar juntas, e categoria sem empréstimo não pode aparecer.

**Decisão:** O pipeline é: todos os empréstimos, a categoria do item de cada um, descarte das categorias nulas, conversão para minúsculas e groupingBy(categoria, TreeMap::new, counting()). Cada passo fica em uma linha. O resultado vem da operação terminal collect, sem lista ou contador externo. Categoria sem empréstimo não aparece porque o agrupamento nasce dos empréstimos, não do cadastro de itens. O TreeMap deixa a saída em ordem alfabética, o que torna o relatório previsível ao imprimir.

**Alternativa rejeitada:** Um laço duplo (usuários e empréstimos) com um Map<String, Long> e merge. Funciona, mas mistura em um só bloco a travessia, a normalização e a contagem, e muta um mapa de fora. O groupingBy com counting nomeia exatamente essa intenção.

**Consequência:** A normalização usa toLowerCase(Locale.ROOT), para não depender do idioma da máquina. Itens cadastrados com categoria null (o acervo não valida esse campo) são ignorados em vez de derrubar o relatório com NullPointerException. Esse comportamento é uma escolha nossa, já que o enunciado não trata o caso.


**3. taxaDeOcupacaoDoAcervo: Streams com filter e count**

**Contexto:** A taxa é a razão entre exemplares EMPRESTADO e exemplares em circulação, isto é, todos menos os INDISPONIVEL. Sem exemplares em circulação, o resultado é 0.0 (evita divisão por zero). Exemplares RESERVADO contam na circulação, mas não como emprestados.

**Decisão:** Um primeiro pipeline (flatMap dos exemplares de cada item e filter que descarta INDISPONIVEL) produz a lista dos exemplares em circulação. Um segundo pipeline sobre essa lista conta os EMPRESTADO. A divisão acontece no return, com a guarda para lista vazia.

**Alternativa rejeitada:** Um único laço com dois contadores (emprestados e emCirculacao) alterados dentro do corpo, ou um forEach somando em variável externa, que é efeito colateral e não é permitido nesta entrega. Também foi descartado repetir a travessia completa do acervo duas vezes: o primeiro pipeline é materializado uma vez e reaproveitado.

**Consequência:** A lógica de "o que é circulação" fica em um único filter legível. O custo é percorrer a lista de circulação duas vezes, o que é irrelevante para o tamanho dos dados do sistema e mais claro do que um acumulador manual.


**4. itensMaisEmprestados: Streams com groupingBy, sorted e limit**

**Contexto:** O relatório devolve os n itens com mais empréstimos (ativos e devolvidos), do maior para o menor. Empate se resolve pelo título em ordem alfabética, ignorando maiúsculas. Itens sem empréstimo não aparecem. Havendo menos de n, devolve os que houver. n <= 0 é inválido.

**Decisão:** Primeiro valida-se n <= 0 e lança-se DadosInvalidosException, antes de qualquer trabalho. Depois, uma contagem por item (groupingBy do Item de cada empréstimo com counting) e um pipeline de quatro linhas: sorted com um comparador nomeado, limit(n), map para paraView() e toList(). O comparador é uma constante da classe, MAIS_EMPRESTADOS_PRIMEIRO, composta por contagem decrescente, depois título com String.CASE_INSENSITIVE_ORDER, depois código do item como último critério. Com isso o pipeline principal se lê como uma frase.

**Alternativa rejeitada:** Ordenar uma lista de ItemView com um comparador escrito como lambda de várias linhas dentro do sorted, ou manter um contador por item dentro de um laço. A primeira deixa o pipeline longo e difícil de ler; a segunda reintroduz mutação de estado externo. Também foi rejeitado usar o Collator do listarItens() para o desempate, porque o enunciado pede "ignorando maiúsculas", e não regras de acentuação.

**Consequência:** A visão (ItemView) é criada só para os itens que entram no resultado, no momento da consulta, então reflete exemplares e disponibilidade atuais. O critério final por código garante ordem determinística mesmo com dois títulos idênticos. Limitação conhecida: CASE_INSENSITIVE_ORDER compara caractere a caractere, então títulos acentuados podem ficar em posição diferente da que o Collator de listarItens() daria. O agrupamento por Item usa identidade de objeto, o que é correto porque o acervo mantém uma única instância de Item por código.


**5. usuariosComAtraso: Streams com filter, anyMatch e sorted**

**Contexto:** O relatório lista usuários com pelo menos um empréstimo não devolvido cuja data prevista é anterior à data consultada. No próprio dia previsto ainda não há atraso, igual a listarAtrasados. Cada usuário aparece uma vez, em ordem de matrícula. data nula é inválida.

**Decisão:** Valida-se data == null primeiro. O pipeline é: usuários, filter com anyMatch(emprestimo -> emprestimo.estaAtrasadoEm(data)), sorted por matrícula, map para paraView() e toList(). Usar anyMatch dentro do filter garante que cada usuário aparece uma vez, mesmo com vários empréstimos atrasados, sem precisar de distinct(). A regra de atraso vem de Emprestimo.estaAtrasadoEm, a mesma usada por listarAtrasados, então a fronteira do dia previsto é idêntica nas duas operações.

**Alternativa rejeitada:** Reaproveitar emprestimos().listarAtrasados(data), extrair a matrícula de cada EmprestimoView, aplicar distinct() e buscar cada usuário por buscarUsuario (que lança exceção verificada). Isso acopla o relatório a outro serviço e obriga a tratar uma exceção que nunca deveria ocorrer dentro de um lambda. Um laço com uma lista de "já adicionados" também foi descartado por ser estado externo.

**Consequência:** O UsuarioView devolvido reflete o estado no momento da consulta. A ordenação é pela matrícula como String, conforme o enunciado ("em ordem de matrícula"). Se no futuro as matrículas deixarem de ter tamanho fixo, a ordem lexicográfica pode diferir da numérica.


**6. Validação antes de qualquer leitura**

**Contexto:** O enunciado manda que argumentos inválidos (n <= 0 em itensMaisEmprestados e data nula em usuariosComAtraso) resultem em DadosInvalidosException, antes de qualquer alteração de estado.

**Decisão:** A validação é a primeira instrução de cada método, antes de abrir qualquer Stream, usando a mesma DadosInvalidosException (não verificada) que o restante do sistema já usa para entradas inválidas.

**Alternativa rejeitada:** Deixar a falha acontecer naturalmente (por exemplo, NullPointerException dentro do filter, ou limit(-1) lançando IllegalArgumentException). Isso vaza exceções que não fazem parte do contrato.

**Consequência:** O comportamento nos casos inválidos é o mesmo em todos os relatórios e aparece em um lugar fácil de testar.


**7. importarItensEmLote é tudo ou nada**

**Contexto:** O método está no contrato congelado e devolve um `int`. O contrato não diz o que fazer com linhas inválidas ou códigos repetidos.

**Decisão:** O arquivo é lido e validado dentro do próprio método, em duas fases. Na primeira, cada linha é conferida (cinco campos separados por `;`, código e título preenchidos, ano numérico, código sem repetição no arquivo nem no acervo) sem tocar no acervo. O cabeçalho (`codigo;titulo;...`) e as linhas em branco são ignorados. Na segunda fase, os itens são cadastrados com `cadastrarItem` e a quantidade é devolvida. Qualquer problema lança `PersistenciaException` com o número da linha. `arquivo` nulo lança `DadosInvalidosException`.

**Alternativa rejeitada:** Pular as linhas ruins e devolver só quantas deram certo. O `int` devolvido não diz quais foram recusadas, então o erro passaria em silêncio. Cadastrar linha a linha e parar no primeiro erro também foi descartado, porque deixaria o acervo com metade do lote.

**Consequência:** Se não houve exceção, todos os itens do arquivo entraram. Reimportar um arquivo cujos códigos já estão no acervo é recusado. O formato não tem escape: um `;` dentro de um campo corrompe a linha.