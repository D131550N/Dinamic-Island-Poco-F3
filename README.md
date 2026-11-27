# Ilha Dinâmica para POCO F3 (sem root)

App Android que mostra as notificações de **qualquer app** numa ilha preta em volta da câmera frontal, no estilo da **HyperIsland do HyperOS 3** e da Dynamic Island. Música, chamadas, timers, navegação e downloads ficam **centralizados em volta da câmera**. Ao tocar, a ilha cresce com animação de mola.

Feito e testado (em renderização) para o **POCO F3 com HyperOS 1.0.5 / Android 13**, mas funciona em qualquer Android 8+ com câmera furada no topo.

| Música compacta | Chamada + música |
|---|---|
| ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s02_musicaCompacta.png) | ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s03_chamadaMaisMusica.png) |

| Notificação (cartão) | Notificação (pílula, igual ao aviso do sistema) |
|---|---|
| ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s04_notificacaoCartao.png) | ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s06_notificacaoPilula.png) |

| Player expandido | Notificação com ações |
|---|---|
| ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s07_musicaExpandida.png) | ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s05_notificacaoExpandida.png) |

| Chamada | Timer | Download |
|---|---|---|
| ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s08_chamadaExpandida.png) | ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s09_timerExpandido.png) | ![](app/src/test/snapshots/images/com.ilha.dinamica_IslandSnapshotTest_s13_downloadExpandido.png) |

## O que ele faz

- **Notificações de todos os apps** (WhatsApp, Telegram, Instagram, e-mail…) aparecem na ilha com foto, título e mensagem, e somem sozinhas depois de alguns segundos.
  - Dois estilos: **Cartão** (HyperOS 3) ou **Pílula**, igual ao aviso nativo "Não perturbe ativado": título à esquerda da câmera, mensagem à direita e texto rolando.
  - Deslize para baixo para ver as ações (**Responder**, Marcar como lida…). A resposta rápida funciona com WhatsApp, Telegram, SMS etc.
- **Música centralizada**: capa do álbum à esquerda da câmera e ondas animadas à direita, na cor da capa. Toque para abrir o player completo, com barra de progresso arrastável e anterior / play-pause / próxima.
- **Atividades ao vivo**:
  - Chamadas (telefone, WhatsApp…) com duração e botões Atender/Desligar. Chamada recebida abre a ilha sozinha.
  - Timers, cronômetros e gravações com contagem ao lado da câmera.
  - Navegação (Maps/Waze), com a seta da próxima manobra.
  - Downloads, com anel de progresso.
  - Carregamento: mostra a bateria ao conectar o cabo.
  - Duas atividades ao mesmo tempo: a segunda vira uma bolinha ao lado, como no iPhone.
- **Gestos**: tocar expande ou abre o app; segurar abre o app; deslizar para cima dispensa; deslizar para baixo mostra as ações ou abre a central; tocar fora recolhe.
- **Ajuste fino da posição**: altura, subir/descer, esquerda/direita e largura, com a ilha real aparecendo enquanto você ajusta.
- Esconde em tela cheia (vídeos e jogos), na horizontal e na tela de bloqueio. Respeita o Não perturbe e tem filtro por app.
- **Privacidade**: o app **não tem permissão de internet**. Nada sai do celular.

## Como funciona sem root

Sem root, nenhum app consegue alterar o balão de notificação nativo do HyperOS. Por isso a Ilha Dinâmica **desenha a sua própria ilha** por cima da tela, usando só APIs públicas do Android:

| Peça | API do Android | Para quê |
|---|---|---|
| Ler notificações | `NotificationListenerService` (Acesso às notificações) | Recebe as notificações de todos os apps e acessa as sessões de mídia |
| Desenhar sobre a câmera | `AccessibilityService` + janela `TYPE_ACCESSIBILITY_OVERLAY` | É a única janela que um app comum pode colocar **acima da barra de status** sem root |
| Controlar música | `MediaSessionManager` / `MediaController` | Capa, título, posição, play/pause, pular e buscar |
| Posição da câmera | `DisplayCutout` | Centraliza a ilha no furo da câmera automaticamente |

O serviço de acessibilidade **não lê o conteúdo da tela** (`canRetrieveWindowContent=false`). Ele só desenha a ilha e informa qual app está aberto.

Se você não quiser ativar a acessibilidade, existe o modo alternativo com a permissão "Sobrepor a outros apps". Nesse modo a ilha fica atrás dos ícones da barra de status.

## Instalar

1. Baixe o APK em [`releases/IlhaDinamica-1.0.0.apk`](releases/IlhaDinamica-1.0.0.apk). Ele também é gerado a cada push na aba **Actions** do GitHub, no artefato `IlhaDinamica-apk`.
2. Abra o arquivo no celular e permita instalar apps desconhecidos quando o HyperOS pedir.
3. Abra a **Ilha Dinâmica** e toque em **Configurar permissões**:
   - **Acesso às notificações**: ative "Ilha Dinâmica".
   - **Acessibilidade**: em *Apps baixados* / *Serviços instalados*, ative **"Ilha Dinâmica (sobreposição)"**. O HyperOS mostra um aviso com contagem regressiva; é normal.
4. **Se a opção aparecer cinza ou com o aviso "Configuração restrita"**: o Android 13 bloqueia essas permissões para apps instalados por APK. Vá em *Configurações › Apps › Ilha Dinâmica*, toque nos **3 pontinhos (⋮)** e em **"Permitir configurações restritas"**. Depois volte e ative.
   - Se o seu HyperOS não mostrar essa opção, instale pelo PC com `adb install IlhaDinamica-1.0.0.apk`. Apps instalados via ADB não sofrem essa restrição.
5. Recomendado no HyperOS, para a ilha não ser fechada:
   - **Início automático**: ligado.
   - **Economia de bateria do app**: *Sem restrições*.
   - **Outras permissões**: "Exibir janelas pop-up enquanto executa em segundo plano" (para abrir apps e a resposta rápida pela ilha).
   - Nos recentes, segure o card da Ilha Dinâmica e toque no **cadeado**.
6. Use os botões **Testar** na tela inicial para ver a ilha e ajuste a posição em **Aparência e posição**.

### Evitar notificação duplicada

Como o balão nativo não pode ser removido sem root, o sistema e a ilha vão mostrar a mesma notificação. Para ficar só a ilha, desative **"Notificações flutuantes"** dos apps em *Configurações › Notificações e Central de controle › (app)*. As notificações continuam na central normalmente. Na lista **Apps** da Ilha Dinâmica, o ícone de sino abre direto essa tela.

## Compilar

Requisitos: JDK 17+ e Android SDK (plataforma 36).

```bash
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew assembleDebug
./gradlew recordPaparazziDebug # regenera as imagens de cada estado da ilha (app/src/test/snapshots)
```

O APK é assinado com a chave do projeto (`app/ilha.keystore`). Assim, versões compiladas em qualquer lugar podem ser instaladas por cima da anterior sem perder as permissões. Se for publicar o app, troque por uma chave privada sua.

## Estrutura

```
app/src/main/java/com/ilha/dinamica/
├── service/   NotificationListener (notificações), MediaTracker (música), AccessibilityService (janela)
├── core/      IslandController (máquina de estados, fila de notificações, gestos), ações, dados de teste
├── overlay/   Janela flutuante que redimensiona conforme a animação, geometria da câmera
│   └── ui/    Interface da ilha em Jetpack Compose (pílula, cartão, player, chamada…)
├── ui/        App de configurações (Material 3) e resposta rápida
└── data/      Configurações, modelos e estado compartilhado
```

## Limitações

- O Android esconde sobreposições em algumas telas protegidas, como o instalador de apps e certas telas de segurança.
- As ondas da música são animadas, não leem o áudio de verdade (isso exigiria permissão de microfone).
- Depois de atualizar o app, o Android pode desligar a acessibilidade. É só ativar de novo.
- A posição automática usa o recorte da câmera informado pelo sistema. Se não ficar perfeita, ajuste em *Aparência e posição*.
