# Me Guia

Câmera para Android que **fala com você**. O Me Guia foi feito para pessoas cegas ou com baixa visão gravarem vídeos e tirarem fotos sozinhas: o celular fica apoiado, o aplicativo encontra o seu rosto e diz em voz alta para onde ir até você ficar bem enquadrado. Depois é só dizer "pode gravar".

**[Baixar a versão mais recente (APK)](https://github.com/maxwellro/me-guia/releases/latest/download/MeGuia.apk)** · [Todas as versões](https://github.com/maxwellro/me-guia/releases)

> O aplicativo ainda está em desenvolvimento. Ele é gratuito, não tem anúncios e o código é aberto.

## O que ele faz

- **Orientação por voz:** "um pouco para a direita", "chegue mais perto", "suba um pouco o celular", até centralizar. Um bipe acompanha a aproximação.
- **Selfie ou tripé:** ao abrir, o aplicativo pergunta como vai ser usado. No tripé, a voz diz para onde a pessoa deve ir. Na selfie, com o celular na mão ou no pau de selfie, a voz diz para onde levar o celular, e as folgas são maiores.
- **Enquadramento no tripé:** meio corpo, só o rosto ou corpo inteiro, da cabeça aos pés.
- **Botão do pau de selfie:** o botão do pau de selfie ou de um controle Bluetooth faz o mesmo que o botão grande da tela. Na selfie, os botões de volume do celular também.
- **Comandos de voz:** "pode gravar", "tirar foto", "foto de corpo inteiro", "modo selfie", "modo tripé", "ligar o flash", "caixa de sugestão", "procurar atualização". Contagem de três bipes antes de começar.
- **Tela para todos:** a imagem da câmera ocupa a maior parte da tela, com o botão de gravar embaixo, no meio. Os ajustes mais usados têm o nome escrito em letra grande. O que se usa menos fica em ícones no alto, que o leitor de tela diz pelo nome.
- **Leitores de tela:** o TalkBack ou outro leitor continua ligado e lê os botões. A voz do aplicativo se cala quando ele fala e só volta depois de um instante de silêncio, para as vozes não se atropelarem. A frase de orientação é dita só pela voz do aplicativo.
- **Avisos de enquadramento:** cabeça cortada, rosto fora da imagem, celular torto ou inclinado, corpo virado de lado.
- **Luz:** avisa quando o rosto está escuro, contra a luz ou com sombra, e oferece o flash.
- **Microfone externo:** avisa quando um microfone por cabo ou sem fio está ativo e de onde veio o som do vídeo.
- **Depois de gravar:** corta o silêncio do final e, se a pessoa quiser, coloca uma trilha de fundo com uma música do celular, escolhida pasta por pasta, sem mexer na imagem. Quando a edição foi só um corte no final, fica só o vídeo cortado. Com trilha, o aplicativo pergunta se é para guardar também o original. O original só é apagado depois de conferir o vídeo pronto.
- **Qualidade:** vídeo de HD a 4K, conforme a câmera, com a câmera da frente ou de trás, em pé ou deitado.
- **Sem internet:** o reconhecimento do rosto e do corpo roda dentro do celular. Os vídeos e as fotos ficam na galeria, na pasta "Me Guia".
- **Atualização:** toda vez que você volta ao aplicativo, ele consulta a página de versões deste projeto. Quando sai versão nova ele avisa, baixa e pede ao Android para instalar. Um botão diz a versão instalada e procura na hora. Você só precisa baixar o arquivo na primeira vez.

## Instalar

1. Baixe o arquivo `MeGuia.apk` pelo link acima, no próprio celular.
2. Abra o arquivo e permita a instalação quando o Android perguntar.
3. Em celulares Samsung, se a instalação for bloqueada, desligue o "Bloqueador automático" em Configurações, Segurança e privacidade. Depois de instalar, ligue de novo.

Precisa de Android 10 ou mais novo.

## Situação do projeto

- Versões até a 0.16 foram usadas em um Galaxy A54 com TalkBack.
- As versões seguintes passam em todos os testes automáticos, mas ainda foram pouco testadas em aparelhos. Outros leitores de tela (Jieshuo, Prudence) e outras marcas (Xiaomi, Motorola) precisam de teste.
- Relatos de erro e sugestões são muito bem-vindos, em [Issues](https://github.com/maxwellro/me-guia/issues) ou pela caixa de sugestão do próprio aplicativo.

## Montar a partir do código

Você precisa do JDK 17 e do Android SDK (plataforma 37 e build-tools), com a variável `ANDROID_HOME` apontando para o SDK. O download automático de partes do SDK está desligado em `gradle.properties`.

```
./gradlew testSiteDebugUnitTest assembleSiteDebug
```

O APK sai em `app/build/outputs/apk/site/debug`.

Há duas variantes. A `site` é a que sai aqui e se atualiza sozinha. A `loja` não tem a atualização nem a permissão de instalar, porque a Play Store proíbe que um aplicativo se atualize por fora dela.

- **Assinatura:** sem configuração, a montagem usa a chave de depuração da sua máquina. Para usar uma chave sua, crie `ferramentas/assinatura/assinatura.properties` com os campos `arquivo`, `nome` e `senha`. Essa pasta nunca vai para o repositório.
- **Caixa de sugestão:** se existir `ferramentas/sugestao/endereco.txt` com o endereço de um serviço seu, as sugestões vão para ele. O formato do envio está em `app/src/main/kotlin/br/com/meguia/sugestao/Correio.kt`. Sem o endereço, o texto é entregue ao WhatsApp.
- **Atualização:** só a montagem assinada com a chave do projeto procura versão nova. Para o seu aplicativo se atualizar, troque o endereço `LANCAMENTOS` em `app/build.gradle.kts` pelo dos seus lançamentos.

## Por dentro

| Pasta | O que tem |
|---|---|
| `app/src/main/kotlin/br/com/meguia/orientacao` | Regras de enquadramento, frases e avisos de luz. Sem Android, fáceis de testar |
| `.../rosto` | Detecção de rosto, corpo e malha do rosto com o ML Kit |
| `.../camera` | CameraX, gravação, foto e microfone externo |
| `.../voz` | Voz do aplicativo, comandos e convivência com leitores de tela |
| `.../edicao` | Corte do final e trilha de fundo, sem recodificar a imagem |
| `.../sugestao` | Caixa de sugestão |
| `.../doacao` | Pedido de doação, que só aparece quando quem monta o aplicativo informa uma chave |
| `.../atualizacao` | Aviso de versão nova, download e instalação |
| `.../tela` | A tela única do aplicativo |
| `app/src/test` | Testes automáticos das regras |

O código, os nomes e os comentários estão em português, de propósito.

## Usar o código

As versões do Me Guia são lançadas só pela equipe do projeto, e ficam públicas em [Versões](https://github.com/maxwellro/me-guia/releases).

Você pode usar este código para criar o seu próprio aplicativo, com outro nome. A licença é a [MIT](LICENSE).

Quer mudar algo no Me Guia? Abra uma [issue](https://github.com/maxwellro/me-guia/issues) e converse com a gente antes de mandar código.

O aplicativo usa o [CameraX](https://developer.android.com/media/camera/camerax) (Apache 2.0) e o [ML Kit](https://developers.google.com/ml-kit) do Google, que tem termos de uso próprios.