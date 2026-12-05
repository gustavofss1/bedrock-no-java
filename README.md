# Bedrock no Java (Bedrock UI)

Mod para **Minecraft Java 1.21.1 (NeoForge)** que deixa o Java com a interface e os controles de toque do **Bedrock**.

## O que já funciona (v0.1.0)

### Controles de toque

| Bedrock | No mod |
|---|---|
| Direcional no canto inferior esquerdo | ▲ ▼ ◀ ▶. Deslize o dedo entre as setas para trocar de direção |
| Diagonais ao andar para frente | ◤ ◥ aparecem enquanto você segura ▲ |
| Botão do meio do direcional | Liga/desliga agachar |
| Botão de pular | Canto inferior direito. Toque duplo no criativo para voar |
| Arrastar na tela | Olhar em volta |
| Toque rápido | Usar item / colocar bloco |
| Segurar parado | Quebrar bloco / atacar; com comida, poção, arco, escudo… na mão: comer / usar |
| Tocar na hotbar | Troca o slot |
| Botão `•••` | Abre o inventário |
| Topo direito | Câmera (olho: 1ª/3ª pessoa), chat e pausa |
| Botão à esquerda da hotbar | Largar item: toque = um, segurar = o monte todo |
| Voando no criativo | Botões de subir e descer no lugar do pular (toque duplo no pular para voar/pousar) |

### Inventário, bancada, baú, fornalha… (todas as telas com slots)

| Bedrock | No mod |
|---|---|
| Tocar no item e depois no lugar | O item vai para onde você tocou (com moldura branca no item selecionado) |
| Tocar num slot que já tem item | Os dois trocam de lugar |
| Toque duplo no item | Vai na hora para o outro lado (inventário ↔ hotbar, baú ↔ inventário) |
| Toque duplo no resultado da bancada | Fabrica tudo o que der e manda pro inventário |
| Segurar o dedo num monte | Pega a metade |
| Tocar de novo no item / fora da janela | Desmarca (o item volta para o lugar, nada cai no chão) |
| Botão **X** no canto superior direito | Fecha a tela |

No inventário e na bancada o layout é o do Bedrock: barra de título com o **X**, e o painel de receitas
sempre aberto à esquerda, com abas (Tudo, Construção, Equipamento, Itens, Redstone). Receitas que dá
para fazer aparecem primeiro; as que faltam material ficam vermelhas.

- **Tocar na receita** fabrica uma vez e manda o item para o inventário.
- **Toque duplo na receita** fabrica tudo o que der.
- **Receita vermelha (falta material):** o toque mostra na grade, em transparente, como ela é feita.
- Arraste o dedo no painel para rolar.
- **Buscar receitas:** toque na caixa em cima do painel e digite (pelo teclado do launcher).
  A busca procura em todas as abas; tocar numa aba limpa a busca.

Lapidador, tear e villager: arraste o dedo na lista para rolar. Só um toque sem arrastar escolhe
a receita, o padrão ou a troca, então rolar não escolhe nada sem querer.

- **Villager:** barra de título com o nome e o nível; escolha a troca e use o botão verde **Trocar**
  (toque = troca uma vez, toque duplo = troca tudo o que der).
- **Mesa de encantamento:** o primeiro toque numa opção só mostra o que ela dá (moldura branca);
  o segundo toque encanta.
- **Bigorna:** barra de título com o X.

### Menus (principal, pausa, opções, lista de mundos/servidores…)

Continuam com o visual do Java, mas ficam usáveis no toque: arrastar o dedo numa lista rola a lista
(sem apertar o botão que estava embaixo do dedo), e um toque simples clica normal.

### Multitoque (andar e olhar ao mesmo tempo)

Nos launchers compatíveis com o mod **TouchController** (Zalith Launcher 2, Fold Craft Launcher,
Amethyst…) o Bedrock UI recebe todos os dedos de verdade: dá para segurar o direcional com um dedo e
olhar, pular ou quebrar com outro. Nos outros launchers funciona com um dedo por vez.

O launcher só liga o multitoque quando acha um mod com id `touchcontroller`, então o Bedrock UI
se apresenta também com esse id (aparece como "Bedrock UI (multitoque)" na lista de mods).
**Não instale o TouchController junto**, os dois brigariam pelos dedos.
Se der, apague os botões do próprio launcher (crie um layout de controles vazio), para não ficarem
dois conjuntos de botões na tela.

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

- [x] Inventário, bancada, baú etc.: tocar e tocar para mover, toque duplo, segurar para dividir, botão X
- [x] Inventário e bancada no layout do Bedrock (abas de receitas, tocar na receita fabrica)
- [x] Ícones próprios nos botões de toque
- [x] Multitoque (launchers compatíveis com TouchController)
- [x] Menus usáveis no toque (arrastar para rolar)
- [ ] Menu principal, pausa e configurações no estilo Bedrock

## Sobre o multitoque

O Minecraft Java (LWJGL/GLFW) não recebe multitoque sozinho: a maioria dos launchers entrega o toque
como **um mouse**. O multitoque só funciona quando o launcher fala o protocolo do TouchController
(ele passa a variável `TOUCH_CONTROLLER_PROXY_SOCKET` para o jogo). Se o seu launcher não tiver isso,
os controles continuam funcionando com um dedo por vez. Não instale o mod TouchController junto: os
dois disputariam a mesma conexão.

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
