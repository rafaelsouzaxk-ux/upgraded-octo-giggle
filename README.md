# NEXUS REBOOT X — ANDROID POCKET MINI (v2, código-fonte)

Launcher gamer (azul-cobalto / ciano / verde-lima). Pacote `com.nexus.rebootx`. Java, sem bibliotecas externas, minSdk 21.

## STATUS HONESTO
- Escrito sem Android SDK, Gradle nem aparelho. **NÃO foi compilado nem testado.** Se o GitHub Actions acusar erro, mande o log.
- APK gerado é *debug* (não assinado para distribuição).

## Compilar no GitHub
Coloque o CONTEÚDO da pasta `nexus/` na raiz do repositório (precisa existir `.github/workflows/build.yml`, `app/`, `build.gradle`...).
Actions > "Build NEXUS REBOOT X" > Run workflow > baixe o artefato `NEXUS-REBOOT-X-debug`.

## O que é real
| Recurso | Arquivo |
|---|---|
| Início com herói (personagem 3D), relógio, painel rápido (abre telas oficiais), favoritos, recentes | MainActivity |
| Jogos: detecção automática + manual, chips Todos/Favoritos/Recentes/Emuladores | MainActivity |
| 3 temas de cor, 4 cenários (voxel dia/noite procedurais; floresta e cristal com suas imagens) | Prefs, BgView |
| 6 perfis gráficos + 6 sliders que mudam o desenho de verdade | BgView |
| Monitor: bateria, RAM livre, FPS do NEXUS, gráficos de 60 s, relatório copiável | SystemMonitor, Spark |
| DEVBOOST (5 perfis, restaurar anterior): só mexe em efeitos/movimento/tela ligada DENTRO do NEXUS | Prefs |
| Modo leve automático: bateria ≥ 41 °C ou ≤ 15% sem carregar | MainActivity, BgView |
| Filtro de cor de tela sobre todos os apps (noturno, cinema, lima, escurecer) | FilterService |
| Atalhos ULTRAPHONE (tela, som, Wi-Fi, bateria, armazenamento, apps, desenvolvedor) | MainActivity |
| Controle físico: L1/R1 trocam de aba, B volta; D-pad usa foco do Android | MainActivity |
| Exportar/importar tema (área de transferência, validado), restaurar padrão | Prefs |

## Filtro de tela
Ligue em Ajustes do Android > Acessibilidade > "NEXUS Filtro de tela". Android 13+ pode exigir "Permitir configurações restritas" na tela de info do app.
É uma película de cor: **não** é shader, **não** muda saturação, **não** lê a tela.

## Limites do Android (sem root)
Nenhum app comum consegue: aplicar shaders de Minecraft em outros apps, saturar o sistema, fazer overclock, liberar RAM de outros apps, impedir aquecimento/travamento, ligar/desligar Wi-Fi ou Bluetooth sozinho.

## Pendente
Papel de parede animado do sistema, widgets, sons, OTA, tema por jogo, reordenar ícones. `char_voxel.webp` está nos recursos mas ainda não é usado na tela.
