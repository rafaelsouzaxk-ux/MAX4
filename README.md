# NEXUS REBOOT X — ANDROID POCKET MINI

Launcher gamer Android nativo, mobile-first, com identidade visual **cartoon cyber-futurista** baseada nas referências fornecidas: azul-cobalto, ciano luminoso, verde-lima, branco e painéis arredondados. O projeto é uma base extensível, não um tema aplicado sobre o aplicativo antigo.

## O que já existe nesta base

- **Home / launcher:** lista de aplicativos instalados, busca, favoritos, recentes e abertura de apps.
- **Gaming Hub:** separação de jogos e atalhos para iniciar sessões de jogo.
- **Interface adaptável:** navegação inferior, grade que adapta colunas e perfis Gamer/Simples.
- **Visual voxel procedural:** céu em gradiente, skyline em blocos, horizonte, grade em perspectiva, partículas e paralaxe pelo sensor quando disponível.
- **Perfis visuais:** preferências persistentes, seleção de perfil e importação/exportação de configuração conforme implementado em `Prefs.java`.
- **Monitor do aparelho:** bateria, tipo de rede, memória do processo/sistema e dados que o Android disponibiliza. Campos indisponíveis não são inventados.
- **Configurações:** acesso às configurações do Android e opção para selecionar o launcher padrão.
- **GitHub Actions:** workflow incluído para compilar um APK de depuração automaticamente e disponibilizá-lo como artefato.

## Como gerar o APK pelo GitHub usando apenas o celular

1. Crie um repositório no GitHub.
2. Extraia o ZIP e envie **o conteúdo da pasta `nexus/`** para a raiz do repositório (não envie uma pasta extra `nexus/nexus`).
3. Abra a aba **Actions** e permita executar workflows, se o GitHub solicitar.
4. O workflow `Build NEXUS REBOOT X APK` inicia em cada push para `main`/`master`; também pode iniciar manualmente em **Actions → Build NEXUS REBOOT X APK → Run workflow**.
5. Quando terminar com sucesso, abra a execução e baixe **NEXUS-REBOOT-X-debug-apk** na seção **Artifacts**. Extraia o ZIP baixado para encontrar `app-debug.apk`.

O primeiro build pode levar alguns minutos. Se falhar, abra a execução e veja o primeiro erro vermelho; o APK só aparece em Artifacts quando a compilação termina com sucesso.

## Abrir no Android Studio

Abra esta pasta como projeto Gradle. O workflow instala Gradle 8.7 e Java 17. Configuração Android: AGP 8.5.2, `compileSdk 34`, `targetSdk 34`, `minSdk 21`.

## Limites e estado de validação

Este código foi entregue como **projeto-fonte**. Não afirmamos que já foi compilado ou testado em um aparelho nesta sessão. O workflow é o caminho para validar a compilação real. O APK de depuração não é um lançamento assinado para distribuição.

- Um launcher normal não consegue aplicar shaders globais dentro de outros aplicativos, fazer overclock real, nem garantir redução de ping.
- O fundo voxel atual usa Canvas e efeitos de desenho; shaders GLSL/OpenGL ES dedicados, wallpaper animado como serviço, widgets próprios, mapeamento completo de controles Bluetooth, arrastar para reordenar e modo console horizontal dedicado são expansões futuras.
- A lista de aplicativos visíveis depende das regras de visibilidade de pacotes do Android e das intents declaradas no manifesto.
- `minSdk 21` é a configuração declarada; a compatibilidade final deve ser validada no aparelho alvo.

## Estrutura

- `app/src/main/java/com/nexus/rebootx/MainActivity.java` — tela inicial, navegação, grade, busca, jogos e configurações.
- `app/src/main/java/com/nexus/rebootx/BgView.java` — cenário gráfico procedural e paralaxe.
- `app/src/main/java/com/nexus/rebootx/Prefs.java` — perfis e preferências persistentes.
- `app/src/main/java/com/nexus/rebootx/SystemMonitor.java` — métricas disponíveis via APIs Android.
- `app/src/main/AndroidManifest.xml` — declaração da aplicação e intents do launcher.
- `.github/workflows/build-apk.yml` — compilação automática do APK.

## Direção de produto

NEXUS REBOOT X é a camada visual gamer do ecossistema NEXUS. A visão de longo prazo conecta launcher Android, perfis de jogo, diagnóstico transparente, personalização visual e ferramentas criativas do ecossistema A7/NEXUS. Recursos futuros devem ser adicionados como módulos testáveis, sem prometer poderes que o Android não permite a um app comum.
