package br.ufpb.dcx.poo.biblioteca;

import br.ufpb.dcx.poo.biblioteca.contrato.Biblioteca;
import br.ufpb.dcx.poo.biblioteca.contrato.ExemplarView;
import br.ufpb.dcx.poo.biblioteca.contrato.ItemView;
import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FacadeEPercistenciaTest {

    @TempDir
    Path pasta;

    @BeforeEach
    void apontarOsDadosParaPastaTemporaria(){
        System.setProperty("biblioteca.dados", pasta.toString());
    }

    @AfterEach
    void desfazerAPropriedade(){
        System.clearProperty("biblioteca.dados");
    }

    @Test
    void categoriaIginoraMaiuculaEOrdenaPorTitulo() throws BibliotecaException{
        Biblioteca biblioteca = Fabrica.novaBiblioteca();
        biblioteca.acervo().cadastrarItem("F1", "Matrix", "Lana e Lilly Wachowski", "ficcao",1999);
        biblioteca.acervo().cadastrarItem("F2", "O Poderoso Chefão", "Francis Ford Coppola", "drama",1972);
        biblioteca.acervo().cadastrarItem("F3", "Interestelar", "Christopher Nolan", "ficcao",2014);

        List<ItemView> filmes = biblioteca.acervo().buscarPorCategoria("FICCAO");
        assertEquals(2, filmes.size());
        assertEquals("Interestelar", filmes.get(0).titulo());
        assertEquals("Matrix", filmes.get(1).titulo());

    }

    @Test
    void estadoSalvoVoltaNumaBibliotecaNova() throws BibliotecaException{
        Biblioteca original = Fabrica.novaBiblioteca();
        original.acervo().cadastrarItem("F1", "Matrix", "Lana e Lilly Wachowski", "ficcao", 1999);
        original.salvar();

        Biblioteca recarregada = Fabrica.novaBiblioteca();
        recarregada.carregar();
        assertEquals("Matrix", recarregada.acervo().buscarItem("F1").titulo());
    }

    @Test
    void arquivoCorrompidoNaoAlteraOEstado() throws BibliotecaException, IOException {
        Biblioteca biblioteca = Fabrica.novaBiblioteca();
        biblioteca.acervo().cadastrarItem("F1", "Matrix", "Lana e Lilly Wachowski", "ficcao", 1999);
        Files.writeString(pasta.resolve("itens.txt"),
                "F2;O Poderoso Chefão;Francis Ford Coppola;drama;1972\nF3;Interestelar;Christopher Nolan\n");

        assertThrows(PersistenciaException.class, biblioteca::carregar);
        assertEquals(1, biblioteca.acervo().listarItens().size());
    }

    @Test
    void cicloCompletoSalvaERestauraTodasAsEntidadesSemColidirIds() throws BibliotecaException {
        Biblioteca original = Fabrica.novaBiblioteca();
        original.acervo().cadastrarItem("L1", "Clean Code", "Robert Martin", "Computacao", 2008);
        original.acervo().adicionarExemplar("L1", "T1");
        original.acervo().adicionarExemplar("L1", "T2");
        original.acervo().adicionarExemplar("L1", "T3");
        original.acervo().baixarExemplar("T3");

        original.usuarios().cadastrarUsuario("U1", "Ana");
        original.usuarios().cadastrarUsuario("U2", "Bruno");
        original.usuarios().cadastrarUsuario("U3", "Carlos");
        original.usuarios().desativarUsuario("U3");

        LocalDate hoje = LocalDate.of(2026, 5, 10);
        String idEmp1 = original.emprestimos().emprestar("T1", "U1", hoje);
        original.emprestimos().devolver("T1", hoje.plusDays(2));
        String idEmp2 = original.emprestimos().emprestar("T1", "U1", hoje.plusDays(3));
        String idEmp3 = original.emprestimos().emprestar("T2", "U2", hoje.plusDays(3));
        String idRes1 = original.emprestimos().reservar("L1", "U1", hoje.plusDays(4));

        original.salvar();

        Biblioteca recarregada = Fabrica.novaBiblioteca();
        recarregada.carregar();

        // Verifica status dos exemplares
        List<ExemplarView> exemplares = recarregada.acervo().listarExemplares("L1");
        assertEquals(StatusExemplar.EMPRESTADO, exemplares.get(0).status());
        assertEquals(StatusExemplar.EMPRESTADO, exemplares.get(1).status());
        assertEquals(StatusExemplar.INDISPONIVEL, exemplares.get(2).status());

        // Verifica status dos usuários
        assertTrue(recarregada.usuarios().buscarUsuario("U1").ativo());
        assertFalse(recarregada.usuarios().buscarUsuario("U3").ativo());

        // Verifica histórico de empréstimos e reservas
        assertEquals(2, recarregada.emprestimos().listarEmprestimosDoUsuario("U1").size());
        assertEquals(1, recarregada.emprestimos().listarReservas("L1").size());
        assertEquals(idRes1, recarregada.emprestimos().listarReservas("L1").get(0).id());

        // Verifica que novos IDs gerados após carregar não colidem com os antigos
        recarregada.emprestimos().devolver("T2", hoje.plusDays(5));
        String idEmpNovo = recarregada.emprestimos().emprestar("T2", "U1", hoje.plusDays(5));
        String idResNova = recarregada.emprestimos().reservar("L1", "U2", hoje.plusDays(5));

        assertNotEquals(idEmp1, idEmpNovo);
        assertNotEquals(idEmp2, idEmpNovo);
        assertNotEquals(idEmp3, idEmpNovo);
        assertNotEquals(idRes1, idResNova);
    }

    @Test
    void falhaAoCarregarEmprestimoComUsuarioInexistenteNaoAlteraEstadoAtual()
            throws BibliotecaException, IOException {
        Biblioteca biblioteca = Fabrica.novaBiblioteca();
        biblioteca.acervo().cadastrarItem("L1", "Java Efetivo", "Joshua Bloch", "Computacao", 2018);
        biblioteca.acervo().adicionarExemplar("L1", "T1");
        biblioteca.salvar();

        // Corrompe emprestimos.txt referenciando usuário inexistente U999
        Files.writeString(pasta.resolve("emprestimos.txt"), "E1;U999;T1;2026-05-10;\n");

        assertThrows(PersistenciaException.class, biblioteca::carregar);
        assertEquals(1, biblioteca.acervo().listarItens().size());
        assertEquals(1, biblioteca.acervo().listarExemplares("L1").size());
    }


}