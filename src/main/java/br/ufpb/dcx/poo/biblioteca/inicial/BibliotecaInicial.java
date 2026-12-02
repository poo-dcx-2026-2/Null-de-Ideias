package br.ufpb.dcx.poo.biblioteca.inicial;

import br.ufpb.dcx.poo.biblioteca.contrato.*;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.BibliotecaException;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;
import br.ufpb.dcx.poo.biblioteca.persistencia.ArquivoDeBiblioteca;
import br.ufpb.dcx.poo.biblioteca.persistencia.ArquivoDeBiblioteca.*;
import br.ufpb.dcx.poo.biblioteca.persistencia.DiretorioDeDados;
import br.ufpb.dcx.poo.biblioteca.persistencia.LinhaDeItem;

import java.util.*;

public class BibliotecaInicial implements Biblioteca {

    private AcervoEmMemoria acervo = new AcervoEmMemoria();
    private UsuariosEmMemoria usuarios = new UsuariosEmMemoria();
    private EmprestimosEmMemoria emprestimos = new EmprestimosEmMemoria(() -> acervo, usuarios);
    private final RelatoriosEmMemoria relatorios = new RelatoriosEmMemoria(() -> acervo, usuarios);

    @Override
    public AcervoService acervo() {
        return acervo;
    }

    @Override
    public UsuarioService usuarios() {
        return usuarios;
    }

    @Override
    public EmprestimoService emprestimos() {
        return emprestimos;
    }

    @Override
    public RelatorioService relatorios() {
        return relatorios;
    }

    @Override
    public void salvar() throws PersistenciaException {
        List<LinhaDeItem> linhasItens = new ArrayList<>();
        List<LinhaExemplar> linhasExemplares = new ArrayList<>();

        for (Item item : acervo.todosOsItens()) {
            linhasItens.add(new LinhaDeItem(
                    item.getCodigo(), item.getTitulo(), item.getAutoria(),
                    item.getCategoria(), item.getAno()));

            for (Exemplar exemplar : item.getExemplares()) {
                linhasExemplares.add(new LinhaExemplar(
                        item.getCodigo(), exemplar.getTombo(), exemplar.getStatus()));
            }
        }

        List<LinhaUsuario> linhasUsuarios = new ArrayList<>();
        List<LinhaEmprestimo> linhasEmprestimos = new ArrayList<>();
        List<LinhaReserva> linhasReservas = new ArrayList<>();

        for (Usuario usuario : usuarios.todos()) {
            linhasUsuarios.add(new LinhaUsuario(
                    usuario.getMatricula(),
                    usuario.getNome(),
                    usuario.isAtivo(),
                    usuario.getDataDeNascimento(),
                    usuario.getDataFimSuspensao()));

            for (Emprestimo emp : usuario.getEmprestimos()) {
                linhasEmprestimos.add(new LinhaEmprestimo(
                        emp.getId(),
                        usuario.getMatricula(),
                        emp.getExemplar().getTombo(),
                        emp.getDataDoEmprestimo(),
                        emp.getDataDaDevolucao()));
            }
        }

        for (Item item : acervo.todosOsItens()) {
            for (Reserva res : item.getReservas()) {
                linhasReservas.add(new LinhaReserva(
                        res.getId(),
                        res.getCodigoDoItem(),
                        res.getMatricula(),
                        res.getNome(),
                        res.getDataDeReserva(),
                        res.getPosicaoNaFila()));
            }
        }

        DadosBiblioteca dados = new DadosBiblioteca(
                linhasItens, linhasExemplares, linhasUsuarios, linhasEmprestimos, linhasReservas);
        new ArquivoDeBiblioteca(DiretorioDeDados.atual()).gravar(dados);
    }

    @Override
    public void carregar() throws PersistenciaException {
        DadosBiblioteca dados = new ArquivoDeBiblioteca(DiretorioDeDados.atual()).ler();

        AcervoEmMemoria novoAcervo = new AcervoEmMemoria();
        UsuariosEmMemoria novosUsuarios = new UsuariosEmMemoria();
        EmprestimosEmMemoria novosEmprestimos = new EmprestimosEmMemoria(() -> novoAcervo, novosUsuarios);

        try {
            // 1. Validar e reconstruir itens
            for (LinhaDeItem linha : dados.itens()) {
                novoAcervo.cadastrarItem(
                        linha.codigo(), linha.titulo(), linha.autoria(), linha.categoria(), linha.ano());
            }

            // 2. Validar e reconstruir exemplares com seu status exato
            for (LinhaExemplar linha : dados.exemplares()) {
                novoAcervo.adicionarExemplar(linha.codigoItem(), linha.tombo());
                Exemplar exemplar = novoAcervo.buscarExemplarOuFalhar(linha.tombo());
                exemplar.restaurarStatus(linha.status());
            }

            // 3. Validar e reconstruir usuários
            for (LinhaUsuario linha : dados.usuarios()) {
                novosUsuarios.cadastrarUsuario(linha.matricula(), linha.nome());
                Usuario usuario = novosUsuarios.buscarUsuarioOuFalhar(linha.matricula());
                usuario.setAtivo(linha.ativo());
                usuario.setDataDeNascimento(linha.dataNascimento());
                usuario.restaurarSuspensao(linha.dataFimSuspensao());
            }

            // 4. Validar e reconstruir histórico de empréstimos + maior ID
            int maiorIdEmprestimo = 0;
            Set<String> idsEmprestimos = new HashSet<>();
            for (LinhaEmprestimo linha : dados.emprestimos()) {
                if (linha.id() == null || linha.id().isBlank() || !idsEmprestimos.add(linha.id())) {
                    throw new PersistenciaException("ID de empréstimo inválido ou duplicado: " + linha.id());
                }
                Usuario usuario = novosUsuarios.buscarUsuarioOuFalhar(linha.matricula());
                Exemplar exemplar = novoAcervo.buscarExemplarOuFalhar(linha.tombo());

                Emprestimo emp = new Emprestimo(linha.id(), usuario, exemplar, linha.dataEmprestimo());
                if (linha.dataDevolucao() != null) {
                    emp.registrarDevolucao(linha.dataDevolucao());
                }
                usuario.restaurarEmprestimo(emp);
                maiorIdEmprestimo = Math.max(maiorIdEmprestimo, extrairNumeroId(linha.id(), "E"));
            }

            // 5. Validar e reconstruir reservas na ordem da fila + maior ID
            int maiorIdReserva = 0;
            Set<String> idsReservas = new HashSet<>();
            List<LinhaReserva> reservasOrdenadas = new ArrayList<>(dados.reservas());
            reservasOrdenadas.sort(Comparator.comparingInt(LinhaReserva::posicaoNaFila));

            for (LinhaReserva linha : reservasOrdenadas) {
                if (linha.id() == null || linha.id().isBlank() || !idsReservas.add(linha.id())) {
                    throw new PersistenciaException("ID de reserva inválido ou duplicado: " + linha.id());
                }
                Item item = novoAcervo.buscarItemOuFalhar(linha.codigoItem());
                Usuario usuario = novosUsuarios.buscarUsuarioOuFalhar(linha.matricula());

                Reserva reserva = new Reserva(
                        linha.id(), linha.codigoItem(), linha.matricula(),
                        linha.nomeUsuario(), linha.dataReserva(), linha.posicaoNaFila());
                item.restaurarReserva(reserva, usuario);
                maiorIdReserva = Math.max(maiorIdReserva, extrairNumeroId(linha.id(), "R"));
            }

            novosEmprestimos.restaurarContadores(maiorIdEmprestimo, maiorIdReserva);

        } catch (BibliotecaException e) {
            PersistenciaException ex = new PersistenciaException("Dados inválidos no arquivo: " + e.getMessage());
            ex.initCause(e);
            throw ex;
        }

        // Substituição atômica somente após validar 100% dos registros
        this.acervo = novoAcervo;
        this.usuarios = novosUsuarios;
        this.emprestimos = novosEmprestimos;
    }

    private int extrairNumeroId(String id, String prefixo) throws PersistenciaException {
        if (!id.startsWith(prefixo)) {
            throw new PersistenciaException("Formato de ID inesperado: " + id);
        }
        try {
            return Integer.parseInt(id.substring(prefixo.length()));
        } catch (NumberFormatException e) {
            PersistenciaException ex = new PersistenciaException("Número inválido no ID: " + id);
            ex.initCause(e);
            throw ex;
        }
    }
}