# Bedrock no Java (Bedrock UI)

Mod para **Minecraft Java 1.21.1 (NeoForge)** que deixa o Java com a interface e os controles de toque do **Bedrock**.

## O que já funciona (v0.1.0): controles de toque

| Bedrock | No mod |
|---|---|
| Direcional no canto inferior esquerdo | ▲ ▼ ◀ ▶. Deslize o dedo entre as setas para trocar de direção |
| Diagonais ao andar para frente | ◤ ◥ aparecem enquanto você segura ▲ |
| Botão do meio do direcional | Liga/desliga agachar |
| Botão de pular | Canto inferior direito. Toque duplo no criativo para voar |
| Arrastar na tela | Olhar em volta |
| Toque rápido | Usar item / colocar bloco |
| Segurar parado | Quebrar bloco / atacar |
| Tocar na hotbar | Troca o slot |
| Botão `•••` | Abre o inventário |
| Topo direito | Chat (≡) e pausa (II) |

### Compatibilidade: Effortless Building / Effortless Structure

Esses mods abrem o menu de construção (parede, piso, cubo, linha…) enquanto você **segura ALT**.
No celular não tem ALT, então aparece um botão **⚒** acima do pular:

1. Toque em **⚒**: o mod "segura" a tecla e o menu de construção abre.
2. Toque na opção que quiser (parede, quadrado etc.).
3. Ao soltar o dedo, a tecla é solta e o menu fecha. Tocar em ⚒ de novo também solta.

O botão aparece sozinho quando algum mod "Effortless" está instalado (ele usa a tecla que você
configurou para o menu nesse mod). Em Config dá para escolher `ALWAYS` (sempre mostrar, segurando
o ALT esquerdo) ou `NEVER`.

Configurações em **Mods → Bedrock UI → Config**: ligar/desligar, tamanho, opacidade, sensibilidade e tempo para quebrar.

## Próximas etapas

- [ ] Inventário no estilo Bedrock (abas + livro de receitas integrado, toque para fabricar)
- [ ] Baú, fornalha, bancada e outras telas no layout do Bedrock
- [ ] Menu principal, pausa e configurações no estilo Bedrock
- [ ] Texturas próprias para os botões
- [ ] Multitoque (andar e olhar ao mesmo tempo): depende da integração com o launcher

## Limitação atual: um dedo por vez

O Minecraft Java (LWJGL/GLFW) não recebe multitoque. Os launchers de celular (PojavLauncher, Zalith,
Amethyst) entregam o toque ao jogo como **um mouse**. Por isso, nesta versão você não consegue andar
e olhar ao mesmo tempo. Para resolver isso vamos precisar integrar com o protocolo de toque do launcher.

## Como compilar

Precisa de Java 21.

```bash
./gradlew build
```

O arquivo do mod sai em `build/libs/bedrockui-0.1.0.jar`. Coloque-o na pasta `mods` de uma instalação
NeoForge 1.21.1 (no PojavLauncher/Zalith, na pasta `mods` da instância).

Para testar no PC:

```bash
./gradlew runClient
```

**Dica:** no launcher de celular, esconda os botões do próprio launcher (ou use o modo de toque direto)
para não ficar com dois conjuntos de botões na tela.
