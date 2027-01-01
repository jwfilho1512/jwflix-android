# JWFlix para Android

Player de IPTV para celular e tablet que lê contas **Xtream Codes**. Feito em Kotlin com Jetpack Compose e Media3 (ExoPlayer).

O app é só o player. Ele não vem com servidor, canal, lista ou conta: quem usa informa os próprios dados.

## Baixar e instalar

1. No celular, abra a aba **Releases** deste repositório, com a sua conta do GitHub.
2. Baixe o arquivo `.apk` da versão mais nova e toque nele.
3. O Android pede para permitir a instalação de apps dessa fonte. Permita e confirme.

Precisa de Android 8 ou mais novo. Cada envio para o ramo `main` gera um APK novo, que instala por cima do anterior.

## O que tem

- **Entrada:** servidor, usuário e senha, ou o link da lista colado no primeiro campo.
- **Início:** destaques do dia, continuar assistindo, minha lista e fileiras que dá para ligar, desligar, ordenar e trocar por categorias do servidor.
- **TV ao vivo:** categorias, programa no ar, últimos canais vistos e troca de canal sem sair do player.
- **Filmes e séries:** categorias, ordem por data, nome ou nota, página com sinopse e elenco, temporadas e episódios.
- **Busca:** canais, filmes e séries de uma vez, sem ligar para acentos.
- **Player:** retomada de onde parou, próximo episódio automático, áudio e legendas, tamanho da imagem, janela flutuante, dois toques para pular 10 s e gestos de brilho e volume.
- **Quatro temas:** azul, roxo, verde e dourado.

## Visual

A capa em destaque ilumina o app: a cor mais viva dela se espalha pelo fundo e muda junto com o carrossel. A capa tocada voa para a página do filme. O logo, as cores e os ícones de traço são os do JWFlix de PC. Os títulos usam Bricolage Grotesque e os textos usam Figtree, as duas com licença aberta (em `licenses/`).

## Segurança da conta

- A conta fica cifrada com uma chave do Android Keystore, que não sai do aparelho, e fora dos backups.
- No Xtream Codes, usuário e senha vão dentro do endereço de cada pedido. Por isso o app não registra endereços no log e não mostra o texto bruto dos erros.
- Muitos servidores só têm `http`, sem criptografia. O app aceita, tenta `https` primeiro quando o endereço vem sem protocolo e avisa nos ajustes quando a conta usa `http`.

## Mexer no código

Abra a pasta no Android Studio, ou rode `./gradlew assembleRelease` com o Android SDK 35 e o Java 17.

| Pasta | O que tem |
| --- | --- |
| `data/` | conta, catálogo, histórico e regras de navegação |
| `data/xtream/` | endereços e leitura das respostas do servidor |
| `ui/theme/` | temas, tipografia, ícones e a luz de fundo |
| `ui/components/` e `ui/screens/` | peças e telas |
| `player/` | player, gestos e janela flutuante |

Os testes ficam em `app/src/test`. Em `tools/teste` há um servidor Xtream de mentira, com títulos inventados. O fluxo **Telas** do GitHub Actions usa esse servidor para abrir o app em um emulador e guardar as capturas no ramo `capturas`.

## Assinatura

O APK sai com uma chave de debug, criada na primeira execução e guardada no cache do GitHub Actions. Ela serve para instalar direto no aparelho, e não para publicar na Play Store. O GitHub apaga caches parados por 7 dias, então um fluxo curto lê esse cache a cada 5 dias. Se ele for apagado mesmo assim, a próxima versão sai com outra chave e o Android pede para desinstalar a anterior antes.
