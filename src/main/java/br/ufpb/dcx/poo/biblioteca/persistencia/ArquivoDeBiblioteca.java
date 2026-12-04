
package br.ufpb.dcx.poo.biblioteca.persistencia;

import br.ufpb.dcx.poo.biblioteca.contrato.StatusExemplar;
import br.ufpb.dcx.poo.biblioteca.contrato.excecoes.PersistenciaException;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

    public class ArquivoDeBiblioteca {
        private static final String SEPARADOR = ";";
        private final Path diretorio;

        public record LinhaExemplar(String codigoItem, String tombo, StatusExemplar status) {}

        public record LinhaUsuario(String matricula, String nome, boolean ativo,
                                   LocalDate dataNascimento, LocalDate dataFimSuspensao) {}

        public record LinhaEmprestimo(String id, String matricula, String tombo,
                                      LocalDate dataEmprestimo, LocalDate dataDevolucao) {}

        public record LinhaReserva(String id, String codigoItem, String matricula,
                                   String nomeUsuario, LocalDate dataReserva, int posicaoNaFila) {}

        public record DadosBiblioteca(List<LinhaDeItem> itens,
                                      List<LinhaExemplar> exemplares,
                                      List<LinhaUsuario> usuarios,
                                      List<LinhaEmprestimo> emprestimos,
                                      List<LinhaReserva> reservas) {}

        public ArquivoDeBiblioteca(Path diretorio) {
            this.diretorio = diretorio;
        }

        public void gravar(DadosBiblioteca dados) throws PersistenciaException {
            new ArquivoDeItens(diretorio).gravar(dados.itens());

            List<String> linhasExemplares = new ArrayList<>();
            for (LinhaExemplar ex : dados.exemplares()) {
                linhasExemplares.add(String.join(SEPARADOR,
                        ex.codigoItem(), ex.tombo(), ex.status().name()));
            }
            escreverLinhas(diretorio.resolve("exemplares.txt"), linhasExemplares);

            List<String> linhasUsuarios = new ArrayList<>();
            for (LinhaUsuario u : dados.usuarios()) {
                linhasUsuarios.add(String.join(SEPARADOR,
                        u.matricula(),
                        u.nome(),
                        Boolean.toString(u.ativo()),
                        formatarData(u.dataNascimento()),
                        formatarData(u.dataFimSuspensao())));
            }
            escreverLinhas(diretorio.resolve("usuarios.txt"), linhasUsuarios);

            List<String> linhasEmprestimos = new ArrayList<>();
            for (LinhaEmprestimo emp : dados.emprestimos()) {
                linhasEmprestimos.add(String.join(SEPARADOR,
                        emp.id(),
                        emp.matricula(),
                        emp.tombo(),
                        formatarData(emp.dataEmprestimo()),
                        formatarData(emp.dataDevolucao())));
            }
            escreverLinhas(diretorio.resolve("emprestimos.txt"), linhasEmprestimos);

            List<String> linhasReservas = new ArrayList<>();
            for (LinhaReserva res : dados.reservas()) {
                linhasReservas.add(String.join(SEPARADOR,
                        res.id(),
                        res.codigoItem(),
                        res.matricula(),
                        res.nomeUsuario(),
                        formatarData(res.dataReserva()),
                        Integer.toString(res.posicaoNaFila())));
            }
            escreverLinhas(diretorio.resolve("reservas.txt"), linhasReservas);
        }

        public DadosBiblioteca ler() throws PersistenciaException {
            List<LinhaDeItem> itens = new ArquivoDeItens(diretorio).ler();
            List<LinhaExemplar> exemplares = lerExemplares(diretorio.resolve("exemplares.txt"));
            List<LinhaUsuario> usuarios = lerUsuarios(diretorio.resolve("usuarios.txt"));
            List<LinhaEmprestimo> emprestimos = lerEmprestimos(diretorio.resolve("emprestimos.txt"));
            List<LinhaReserva> reservas = lerReservas(diretorio.resolve("reservas.txt"));
            return new DadosBiblioteca(itens, exemplares, usuarios, emprestimos, reservas);
        }

        private List<LinhaExemplar> lerExemplares(Path arquivo) throws PersistenciaException {
            List<LinhaExemplar> lista = new ArrayList<>();
            List<String> linhas = lerLinhasBrutas(arquivo);
            for (int i = 0; i < linhas.size(); i++) {
                String[] campos = separarCampos(linhas.get(i), 3, "exemplares.txt", i + 1);
                try {
                    lista.add(new LinhaExemplar(campos[0], campos[1], StatusExemplar.valueOf(campos[2])));
                } catch (IllegalArgumentException e) {
                    throw falha("Status de exemplar inválido na linha " + (i + 1), e);
                }
            }
            return lista;
        }

        private List<LinhaUsuario> lerUsuarios(Path arquivo) throws PersistenciaException {
            List<LinhaUsuario> lista = new ArrayList<>();
            List<String> linhas = lerLinhasBrutas(arquivo);
            for (int i = 0; i < linhas.size(); i++) {
                String[] campos = separarCampos(linhas.get(i), 5, "usuarios.txt", i + 1);
                if (!"true".equalsIgnoreCase(campos[2]) && !"false".equalsIgnoreCase(campos[2])) {
                    throw new PersistenciaException("Valor booleano inválido na linha " + (i + 1));
                }
                lista.add(new LinhaUsuario(
                        campos[0],
                        campos[1],
                        Boolean.parseBoolean(campos[2]),
                        interpretarData(campos[3], "usuarios.txt", i + 1),
                        interpretarData(campos[4], "usuarios.txt", i + 1)));
            }
            return lista;
        }

        private List<LinhaEmprestimo> lerEmprestimos(Path arquivo) throws PersistenciaException {
            List<LinhaEmprestimo> lista = new ArrayList<>();
            List<String> linhas = lerLinhasBrutas(arquivo);
            for (int i = 0; i < linhas.size(); i++) {
                String[] campos = separarCampos(linhas.get(i), 5, "emprestimos.txt", i + 1);
                LocalDate dataEmp = interpretarData(campos[3], "emprestimos.txt", i + 1);
                if (dataEmp == null) {
                    throw new PersistenciaException("Data de empréstimo ausente na linha " + (i + 1));
                }
                lista.add(new LinhaEmprestimo(
                        campos[0],
                        campos[1],
                        campos[2],
                        dataEmp,
                        interpretarData(campos[4], "emprestimos.txt", i + 1)));
            }
            return lista;
        }

        private List<LinhaReserva> lerReservas(Path arquivo) throws PersistenciaException {
            List<LinhaReserva> lista = new ArrayList<>();
            List<String> linhas = lerLinhasBrutas(arquivo);
            for (int i = 0; i < linhas.size(); i++) {
                String[] campos = separarCampos(linhas.get(i), 6, "reservas.txt", i + 1);
                LocalDate dataRes = interpretarData(campos[4], "reservas.txt", i + 1);
                if (dataRes == null) {
                    throw new PersistenciaException("Data de reserva ausente na linha " + (i + 1));
                }
                try {
                    int posicao = Integer.parseInt(campos[5]);
                    lista.add(new LinhaReserva(campos[0], campos[1], campos[2], campos[3], dataRes, posicao));
                } catch (NumberFormatException e) {
                    throw falha("Posição inválida na linha " + (i + 1), e);
                }
            }
            return lista;
        }

        private void escreverLinhas(Path arquivo, List<String> linhas) throws PersistenciaException {
            try {
                Files.createDirectories(arquivo.getParent());
                try (BufferedWriter saida = Files.newBufferedWriter(arquivo, StandardCharsets.UTF_8)) {
                    for (String linha : linhas) {
                        saida.write(linha);
                        saida.newLine();
                    }
                }
            } catch (IOException e) {
                throw falha("Não foi possível gravar " + arquivo, e);
            }
        }

        private List<String> lerLinhasBrutas(Path arquivo) throws PersistenciaException {
            List<String> linhas = new ArrayList<>();
            if (Files.notExists(arquivo)) {
                return linhas;
            }
            try (BufferedReader entrada = Files.newBufferedReader(arquivo, StandardCharsets.UTF_8)) {
                String linha;
                while ((linha = entrada.readLine()) != null) {
                    linhas.add(linha);
                }
            } catch (IOException e) {
                throw falha("Não foi possível ler " + arquivo, e);
            }
            return linhas;
        }

        private String[] separarCampos(String linha, int esperado, String nomeArquivo, int numero)
                throws PersistenciaException {
            String[] campos = linha.split(SEPARADOR, -1);
            if (campos.length != esperado) {
                throw new PersistenciaException(nomeArquivo + " linha " + numero + " mal formada: " + linha);
            }
            return campos;
        }

        private String formatarData(LocalDate data) {
            return data == null ? "" : data.toString();
        }

        private LocalDate interpretarData(String texto, String arquivo, int linha) throws PersistenciaException {
            if (texto == null || texto.isBlank()) {
                return null;
            }
            try {
                return LocalDate.parse(texto);
            } catch (DateTimeParseException e) {
                throw falha("Data inválida em " + arquivo + " linha " + linha, e);
            }
        }

        private PersistenciaException falha(String mensagem, Exception causa) {
            PersistenciaException ex = new PersistenciaException(mensagem);
            ex.initCause(causa);
            return ex;
        }
    }