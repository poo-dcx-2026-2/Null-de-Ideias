package br.ufpb.dcx.poo.biblioteca;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.ufpb.dcx.poo.biblioteca.contrato.Biblioteca;
import br.ufpb.dcx.poo.biblioteca.contrato.EmprestimoService;
import br.ufpb.dcx.poo.biblioteca.contrato.ExemplarView;
import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.RelatorioService;
import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.UsuarioView;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.DadosInvalidosException;


class RelatoriosTest {

    private static final LocalDate DIA = LocalDate.of(2026, 11, 2);
    private static final int PRAZO = EmprestimoService.PRAZO_EM_DIAS;

    private Biblioteca biblioteca;
    private RelatorioService relatorios;

    @BeforeEach
    void criarBibliotecaComQuatroUsuarios() throws BibliotecaException {
        biblioteca = Fabrica.novaBiblioteca();
        relatorios = biblioteca.relatorios();
        biblioteca.usuarios().cadastrarUsuario("U1", "Ana");
        biblioteca.usuarios().cadastrarUsuario("U2", "Bruno");
        biblioteca.usuarios().cadastrarUsuario("U3", "Carla");
        biblioteca.usuarios().cadastrarUsuario("U4", "Davi");
    }

    @Test
    @DisplayName("emprestimosPorCategoria: sem empréstimos, o mapa é vazio, mesmo com itens cadastrados")
    void categoriasSemEmprestimos() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");

        assertTrue(relatorios.emprestimosPorCategoria().isEmpty());
    }

    @Test
    @DisplayName("emprestimosPorCategoria: conta empréstimos ativos e devolvidos")
    void categoriasContamAtivosEDevolvidos() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");
        emprestar("T1", "U1", DIA);
        devolver("T1", DIA.plusDays(1));
        emprestar("T1", "U2", DIA.plusDays(2));

        assertEquals(Map.of("livro", 2L), relatorios.emprestimosPorCategoria());
    }

    @Test
    @DisplayName("emprestimosPorCategoria: categoria sem empréstimo não aparece")
    void categoriaSemEmprestimoNaoAparece() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");
        item("F1", "Matrix", "filme", "T2");
        item("F2", "Alien", "filme", "T3");
        emprestar("T1", "U1", DIA);
        emprestar("T3", "U2", DIA);
        emprestar("T2", "U3", DIA);

        assertEquals(Map.of("livro", 1L, "filme", 2L), relatorios.emprestimosPorCategoria());
    }

    @ParameterizedTest(name = "categorias \"{0}\" e \"{1}\" somam juntas em \"{2}\"")
    @CsvSource({
            "Livro, livro, livro",
            "LIVRO, Livro, livro",
            "Filme, FILME, filme",
            "livro, livro, livro"
    })
    @DisplayName("emprestimosPorCategoria: categorias com maiúsculas diferentes somam juntas, em minúsculas")
    void categoriasComMaiusculasDiferentes(String primeira, String segunda, String esperada)
            throws BibliotecaException {
        item("I1", "Primeiro", primeira, "T1");
        item("I2", "Segundo", segunda, "T2");
        emprestar("T1", "U1", DIA);
        emprestar("T2", "U2", DIA);

        assertEquals(Map.of(esperada, 2L), relatorios.emprestimosPorCategoria());
    }

    @Test
    @DisplayName("taxaDeOcupacaoDoAcervo: acervo vazio dá 0.0")
    void taxaComAcervoVazio() {
        assertEquals(0.0, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("taxaDeOcupacaoDoAcervo: item sem exemplares dá 0.0")
    void taxaComItemSemExemplares() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro");

        assertEquals(0.0, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @ParameterizedTest(name = "{1} exemplares, {0} emprestados: taxa {2}")
    @CsvSource({
            "0, 4, 0.0",
            "1, 4, 0.25",
            "2, 4, 0.5",
            "3, 4, 0.75",
            "4, 4, 1.0"
    })
    @DisplayName("taxaDeOcupacaoDoAcervo: emprestados divididos pelo total de exemplares")
    void taxaSemBaixados(int emprestados, int total, double esperada) throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", tombos(1, total));
        emprestarOsPrimeiros(emprestados, 1);

        assertEquals(esperada, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @ParameterizedTest(name = "{0} exemplares, {1} baixados, {2} emprestados: taxa {3}")
    @CsvSource({
            "4, 2, 1, 0.5",
            "4, 3, 1, 1.0",
            "3, 1, 0, 0.0",
            "4, 4, 0, 0.0"
    })
    @DisplayName("taxaDeOcupacaoDoAcervo: exemplares baixados saem do denominador")
    void taxaComBaixados(int total, int baixados, int emprestados, double esperada)
            throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", tombos(1, total));
        for (int i = 1; i <= baixados; i++) {
            biblioteca.acervo().baixarExemplar("T" + i);
        }
        emprestarOsPrimeiros(emprestados, baixados + 1);

        assertEquals(esperada, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("taxaDeOcupacaoDoAcervo: exemplar reservado está em circulação, mas não conta como emprestado")
    void taxaComExemplarReservado() throws BibliotecaException {
        item("F1", "Matrix", "filme", "T1");
        emprestar("T1", "U1", DIA);
        biblioteca.emprestimos().reservar("F1", "U2", DIA.plusDays(1));
        devolver("T1", DIA.plusDays(2));

        assertEquals(StatusExemplar.RESERVADO, statusDe("F1", "T1"));
        assertEquals(0.0, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("taxaDeOcupacaoDoAcervo: soma exemplares de itens diferentes")
    void taxaComVariosItens() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1", "T2");
        item("F1", "Matrix", "filme", "T3", "T4");
        emprestar("T1", "U1", DIA);

        assertEquals(0.25, relatorios.taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    @Test
    @DisplayName("itensMaisEmprestados: ordena do mais para o menos emprestado e omite item sem empréstimo")
    void itensOrdenadosPorQuantidade() throws BibliotecaException {
        cenarioComTresItensEmprestados();
        item("D1", "Delta", "livro", "T7");

        assertEquals(List.of("Gama", "Alfa", "Beta"), titulos(relatorios.itensMaisEmprestados(10)));
    }

    @ParameterizedTest(name = "n = {0} devolve {1} itens")
    @CsvSource({
            "1, 1",
            "2, 2",
            "3, 3",
            "4, 3",
            "100, 3"
    })
    @DisplayName("itensMaisEmprestados: limita a n, ou devolve os que houver se forem menos")
    void itensLimitadosAN(int n, int esperados) throws BibliotecaException {
        cenarioComTresItensEmprestados();

        assertEquals(esperados, relatorios.itensMaisEmprestados(n).size());
    }

    @Test
    @DisplayName("itensMaisEmprestados: conta empréstimos ativos e devolvidos")
    void itensContamAtivosEDevolvidos() throws BibliotecaException {
        item("Z1", "Zeta", "livro", "T1");
        item("A1", "Alfa", "livro", "T2");
        emprestar("T1", "U1", DIA);
        devolver("T1", DIA.plusDays(1));
        emprestar("T1", "U2", DIA.plusDays(2));
        emprestar("T2", "U3", DIA);

        assertEquals(List.of("Zeta", "Alfa"), titulos(relatorios.itensMaisEmprestados(2)));
    }

    @Test
    @DisplayName("itensMaisEmprestados: empate se resolve pelo título, ignorando maiúsculas")
    void itensEmpateIgnoraMaiusculas() throws BibliotecaException {
        item("I1", "Banana", "livro", "T1");
        item("I2", "abacaxi", "livro", "T2");
        item("I3", "cereja", "livro", "T3");
        emprestar("T1", "U1", DIA);
        emprestar("T2", "U2", DIA);
        emprestar("T3", "U3", DIA);

        assertEquals(List.of("abacaxi", "Banana", "cereja"), titulos(relatorios.itensMaisEmprestados(3)));
    }

    @Test
    @DisplayName("itensMaisEmprestados: sem empréstimos, devolve lista vazia")
    void itensSemEmprestimos() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");

        assertTrue(relatorios.itensMaisEmprestados(5).isEmpty());
    }

    @Test
    @DisplayName("itensMaisEmprestados: a visão devolvida reflete a disponibilidade no momento da consulta")
    void itensVisaoRefleteEstadoAtual() throws BibliotecaException {
        cenarioComTresItensEmprestados();

        ItemView antes = relatorios.itensMaisEmprestados(1).get(0);
        devolver("T4", DIA.plusDays(1));
        ItemView depois = relatorios.itensMaisEmprestados(1).get(0);

        assertEquals("Gama", antes.titulo());
        assertEquals(3, antes.totalDeExemplares());
        assertEquals(0, antes.exemplaresDisponiveis());
        assertEquals(1, depois.exemplaresDisponiveis());
    }

    @ParameterizedTest(name = "n = {0} é inválido")
    @ValueSource(ints = {0, -1, -100, Integer.MIN_VALUE})
    @DisplayName("itensMaisEmprestados: n menor ou igual a zero lança DadosInvalidosException sem alterar o estado")
    void itensComNInvalido(int n) throws BibliotecaException {
        cenarioComTresItensEmprestados();
        List<UsuarioView> usuariosAntes = biblioteca.usuarios().listarUsuarios();
        List<ItemView> itensAntes = biblioteca.acervo().listarItens();

        assertThrows(DadosInvalidosException.class, () -> relatorios.itensMaisEmprestados(n));

        assertEquals(usuariosAntes, biblioteca.usuarios().listarUsuarios());
        assertEquals(itensAntes, biblioteca.acervo().listarItens());
    }

    @Test
    @DisplayName("usuariosComAtraso: sem empréstimos, devolve lista vazia")
    void atrasoSemEmprestimos() {
        assertTrue(relatorios.usuariosComAtraso(DIA.plusDays(100)).isEmpty());
    }

    @ParameterizedTest(name = "consulta {0} dias após o empréstimo: há atraso = {1}")
    @CsvSource({
            "0, false",
            "13, false",
            "14, false",
            "15, true",
            "16, true",
            "365, true"
    })
    @DisplayName("usuariosComAtraso: no dia previsto ainda não há atraso, só a partir do dia seguinte")
    void atrasoNaFronteiraDoDiaPrevisto(int diasDepois, boolean temAtraso) throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");
        emprestar("T1", "U1", DIA);

        List<UsuarioView> resultado = relatorios.usuariosComAtraso(DIA.plusDays(diasDepois));

        assertEquals(temAtraso, !resultado.isEmpty());
    }

    @Test
    @DisplayName("usuariosComAtraso: a fronteira é o prazo do contrato (14 dias)")
    void atrasoUsaOPrazoDoContrato() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");
        emprestar("T1", "U1", DIA);

        assertTrue(relatorios.usuariosComAtraso(DIA.plusDays(PRAZO)).isEmpty());
        assertEquals(1, relatorios.usuariosComAtraso(DIA.plusDays(PRAZO + 1)).size());
    }

    @Test
    @DisplayName("usuariosComAtraso: empréstimo devolvido no prazo não conta")
    void atrasoIgnoraEmprestimoDevolvido() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1");
        emprestar("T1", "U1", DIA);
        devolver("T1", DIA.plusDays(5));

        assertTrue(relatorios.usuariosComAtraso(DIA.plusDays(60)).isEmpty());
    }

    @Test
    @DisplayName("usuariosComAtraso: cada usuário aparece uma vez, mesmo com vários empréstimos atrasados")
    void atrasoUsuarioUmaVezSo() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1", "T2", "T3");
        emprestar("T1", "U1", DIA);
        emprestar("T2", "U1", DIA);
        emprestar("T3", "U1", DIA.plusDays(1));

        List<UsuarioView> resultado = relatorios.usuariosComAtraso(DIA.plusDays(30));

        assertEquals(1, resultado.size());
        assertEquals("U1", resultado.get(0).matricula());
        assertEquals(3, resultado.get(0).emprestimosAtivos());
    }

    @Test
    @DisplayName("usuariosComAtraso: ordena por matrícula, não pela ordem dos empréstimos")
    void atrasoOrdenadoPorMatricula() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1", "T2", "T3");
        emprestar("T1", "U3", DIA);
        emprestar("T2", "U1", DIA.plusDays(1));
        emprestar("T3", "U2", DIA.plusDays(2));

        List<String> matriculas = relatorios.usuariosComAtraso(DIA.plusDays(30)).stream()
                .map(UsuarioView::matricula)
                .toList();

        assertEquals(List.of("U1", "U2", "U3"), matriculas);
    }

    @Test
    @DisplayName("usuariosComAtraso: só entra quem está atrasado na data consultada")
    void atrasoSoQuemEstaAtrasado() throws BibliotecaException {
        item("L1", "Java Efetivo", "livro", "T1", "T2");
        emprestar("T1", "U1", DIA);
        emprestar("T2", "U2", DIA.plusDays(10));

        List<String> matriculas = relatorios.usuariosComAtraso(DIA.plusDays(15)).stream()
                .map(UsuarioView::matricula)
                .toList();

        assertEquals(List.of("U1"), matriculas);
    }

    @Test
    @DisplayName("usuariosComAtraso: data nula lança DadosInvalidosException")
    void atrasoComDataNula() {
        assertThrows(DadosInvalidosException.class, () -> relatorios.usuariosComAtraso(null));
    }

    @Test
    @DisplayName("os relatórios só leem: nenhum altera usuários, itens, exemplares ou empréstimos")
    void relatoriosNaoAlteramEstado() throws BibliotecaException {
        cenarioComTresItensEmprestados();
        List<UsuarioView> usuariosAntes = biblioteca.usuarios().listarUsuarios();
        List<ItemView> itensAntes = biblioteca.acervo().listarItens();
        List<ExemplarView> exemplaresAntes = biblioteca.acervo().listarExemplares("G1");
        int atrasadosAntes = biblioteca.emprestimos().listarAtrasados(DIA.plusDays(30)).size();

        relatorios.emprestimosPorCategoria();
        relatorios.taxaDeOcupacaoDoAcervo();
        relatorios.itensMaisEmprestados(3);
        relatorios.usuariosComAtraso(DIA.plusDays(30));

        assertEquals(usuariosAntes, biblioteca.usuarios().listarUsuarios());
        assertEquals(itensAntes, biblioteca.acervo().listarItens());
        assertEquals(exemplaresAntes, biblioteca.acervo().listarExemplares("G1"));
        assertEquals(atrasadosAntes, biblioteca.emprestimos().listarAtrasados(DIA.plusDays(30)).size());
    }

    @Test
    @DisplayName("bibliotecas da Fabrica são independentes: relatórios de uma não enxergam a outra")
    void relatoriosDeBibliotecasIndependentes() throws BibliotecaException {
        cenarioComTresItensEmprestados();
        Biblioteca outra = Fabrica.novaBiblioteca();

        assertTrue(outra.relatorios().emprestimosPorCategoria().isEmpty());
        assertTrue(outra.relatorios().itensMaisEmprestados(5).isEmpty());
        assertTrue(outra.relatorios().usuariosComAtraso(DIA.plusDays(30)).isEmpty());
        assertEquals(0.0, outra.relatorios().taxaDeOcupacaoDoAcervo(), 1e-9);
    }

    private void cenarioComTresItensEmprestados() throws BibliotecaException {
        item("A1", "Alfa", "livro", "T1", "T2");
        item("B1", "Beta", "filme", "T3");
        item("G1", "Gama", "livro", "T4", "T5", "T6");
        emprestar("T4", "U1", DIA);
        emprestar("T1", "U1", DIA);
        emprestar("T5", "U2", DIA);
        emprestar("T2", "U2", DIA);
        emprestar("T6", "U3", DIA);
        emprestar("T3", "U4", DIA);
    }

    private void item(String codigo, String titulo, String categoria, String... tombos)
            throws BibliotecaException {
        biblioteca.acervo().cadastrarItem(codigo, titulo, "Autoria", categoria, 2020);
        for (String tombo : tombos) {
            biblioteca.acervo().adicionarExemplar(codigo, tombo);
        }
    }

    private void emprestar(String tombo, String matricula, LocalDate data) throws BibliotecaException {
        biblioteca.emprestimos().emprestar(tombo, matricula, data);
    }

    private void devolver(String tombo, LocalDate data) throws BibliotecaException {
        biblioteca.emprestimos().devolver(tombo, data);
    }

    /** Empresta T{primeiro}, T{primeiro+1}, ... a U1, U2, ... (um empréstimo por usuário). */
    private void emprestarOsPrimeiros(int quantidade, int primeiro) throws BibliotecaException {
        for (int i = 0; i < quantidade; i++) {
            emprestar("T" + (primeiro + i), "U" + (i + 1), DIA);
        }
    }

    private static String[] tombos(int de, int ate) {
        return java.util.stream.IntStream.rangeClosed(de, ate)
                .mapToObj(i -> "T" + i)
                .toArray(String[]::new);
    }

    private StatusExemplar statusDe(String codigoDoItem, String tombo) throws BibliotecaException {
        return biblioteca.acervo().listarExemplares(codigoDoItem).stream()
                .filter(exemplar -> exemplar.tombo().equals(tombo))
                .findFirst()
                .orElseThrow()
                .status();
    }

    @Test
    @DisplayName("importarItensEmLote cadastra os itens do CSV, ignora o cabeçalho e devolve a quantidade")
    void importaItensDoCsv(@TempDir Path pasta) throws Exception {
        Path csv = pasta.resolve("lote.csv");
        Files.writeString(csv, "codigo;titulo;autoria;categoria;ano\nZ1;Titulo A;Autor A;livro;2001\n\nZ2;Titulo B;Autor B;revista;2002\n");
        int antes = biblioteca.acervo().listarItens().size();

        assertEquals(2, relatorios.importarItensEmLote(csv));
        assertEquals(antes + 2, biblioteca.acervo().listarItens().size());
        assertEquals("Titulo B", biblioteca.acervo().buscarItem("Z2").titulo());
    }

    @Test
    @DisplayName("importarItensEmLote é tudo ou nada: uma linha inválida não cadastra nenhum item")
    void importacaoComLinhaInvalidaNaoCadastraNada(@TempDir Path pasta) throws IOException {
        Path csv = pasta.resolve("ruim.csv");
        Files.writeString(csv, "Z1;Titulo A;Autor A;livro;2001\nZ2;Titulo B;Autor B;livro;abc\n");
        int antes = biblioteca.acervo().listarItens().size();

        assertThrows(PersistenciaException.class, () -> relatorios.importarItensEmLote(csv));
        assertEquals(antes, biblioteca.acervo().listarItens().size());
    }

    @Test
    @DisplayName("importarItensEmLote recusa código repetido e arquivo inexistente")
    void importacaoRecusaDuplicadoEArquivoInexistente(@TempDir Path pasta) throws IOException {
        Path csv = pasta.resolve("dup.csv");
        Files.writeString(csv, "Z1;Titulo A;Autor A;livro;2001\nZ1;Outro;Autor B;livro;2002\n");

        assertThrows(PersistenciaException.class, () -> relatorios.importarItensEmLote(csv));
        assertThrows(PersistenciaException.class, () -> relatorios.importarItensEmLote(pasta.resolve("nao-existe.csv")));
        assertThrows(DadosInvalidosException.class, () -> relatorios.importarItensEmLote(null));
    }

    private static List<String> titulos(List<ItemView> itens) {
        return itens.stream().map(ItemView::titulo).toList();
    }
}
