package com.example.sportfy.models;

/** Endereço informado pelo organizador. ViaCEP não retorna o número nem coordenadas GPS. */
public class Endereco {
    private final String cep, logradouro, numero, complemento, bairro, cidade, uf;

    public Endereco(String cep, String logradouro, String numero, String complemento,
                    String bairro, String cidade, String uf) {
        this.cep = cep.trim();
        this.logradouro = logradouro.trim();
        this.numero = numero.trim();
        this.complemento = complemento == null ? "" : complemento.trim();
        this.bairro = bairro.trim();
        this.cidade = cidade.trim();
        this.uf = uf.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public String getCep() { return cep; }
    public String getLogradouro() { return logradouro; }
    public String getNumero() { return numero; }
    public String getComplemento() { return complemento; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
    public String getUf() { return uf; }

    public String formatarParaExibicao() {
        return logradouro + ", " + numero
                + (complemento.isEmpty() ? "" : " • " + complemento)
                + "\n" + bairro + " • " + cidade + "/" + uf
                + "\nCEP: " + cep;
    }

    public String paraPesquisaMaps() {
        // Evite incluir o complemento: quadras/portarias podem confundir a busca do Maps.
        return logradouro + ", " + numero + ", " + bairro + ", " + cidade
                + " - " + uf + ", Brasil, CEP " + cep;
    }
}
