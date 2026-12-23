# VISOR 0.1 — fotografia e composição

Primeira versão independente para Android 10 ou mais recente. Inspirada na ideia de procurar uma composição dentro de uma cena e revelar a foto como filme. Não é uma cópia do código, marca ou serviço Framed.

## Instalação
Baixe Visor-v0.1.apk, abra o arquivo pelo gerenciador de arquivos Android e permita instalação dessa origem somente se o Android solicitar. Instale, abra Visor e conceda a permissão da câmera. O aplicativo não requer conta e não declara permissão de internet. O APK usa chave de desenvolvimento própria (não é uma publicação da Play Store).

## Captura
- 3:4, 4:5, 1:1, 9:16; câmera traseira; flash conforme disponibilidade.
- SCAN sugere um recorte por distribuição de textura, contraste e composição. Rastreia um pequeno padrão de luminância entre frames enquanto houver confiança; pode perder o rastreio com movimento rápido, pouca textura ou mudança de iluminação. Não é IA semântica: não reconhece assuntos nem interpreta a intenção fotográfica.
- Arraste para mover o quadro; gesto de pinça muda o tamanho; toque tenta focar/meter a região.
- O botão de captura fotografa e recorta para a composição selecionada. Importar permite revelação de fotos já existentes pelo seletor de arquivos Android.

## Laboratório
Oito looks: Original; 35mm 400; Tungstênio 800; Slide 100; P&B 400; Instantânea; CCD 2004; Compacta 2007.
São interpretações estéticas por matriz de cor/contraste, saturação e textura; não são perfis medidos de câmeras ou emulsões específicas.
Controle de intensidade, grão extra, vinheta, vazamento de luz, data atual e borda de impressão. Fotos são exportadas em JPEG para Pictures/Visor. O original fica inalterado no importador; a câmera nova guarda uma versão de trabalho enquanto o editor está aberto. Não há biblioteca não destrutiva persistente, RAW, troca de lente ou controles manuais contínuos nesta versão.

## Validação
Compilação Java/Android SDK 35, empacotamento e assinatura verificada. 219 verificações sintéticas do algoritmo de recorte e deslocamento (geometria, proporção, textura, movimento e perda de confiança) passaram.
Não houve teste em aparelho físico nem emulador com câmera. A primeira instalação precisa validar permissão, preview, orientação, captura, rastreio e gravação na galeria. A API de câmera legado depende do dispositivo.

## Desenvolvimento
Fontes Java em src, manifesto XML e ícone vetorial. Não usa bibliotecas de runtime.
build.sh utiliza Android SDK API 35, Build Tools 35.0.0 e ECJ 3.38.0. Os caminhos podem ser configurados por SDK, BT, PLATFORM, ECJ e KEYSTORE. A distribuição do ZIP não inclui a chave privada, SDK ou cache de compilação. Uma chave própria é necessária para assinar builds futuros; para atualizar a instalação atual é necessário usar a mesma chave de desenvolvimento.

## Download
- [APK Android](releases/Visor-v0.1.apk)
- [ZIP de instalação](releases/Visor-instalar-Android.zip)
- [SHA-256](releases/SHA256SUMS.txt)

Primeira versão experimental; ainda sem validação de captura em dispositivo físico.
