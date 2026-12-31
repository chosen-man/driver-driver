# Driver Driver para Android

[English](en.md) · [Español](es.md) · **Português (Brasil)** · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Encontre drivers de GPU para o seu emulador, acompanhe os criadores no GitHub e anote qual versão funcionou em cada jogo. Dá para usar no celular, tablet, console portátil ou Android TV com um emulador compatível.

**[Baixar o APK mais recente](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> O APK instala o Driver Driver. O ZIP ou ADPKG é o arquivo que você escolhe no emulador.

## Preciso trocar o driver?

Se o jogo já roda bem e a imagem está boa, mantenha o driver do sistema. Se faltarem texturas ou o jogo fechar sozinho, outro driver pode ajudar. Confira se o emulador aceita drivers externos. O Turnip funciona em algumas GPUs Qualcomm Adreno. Se a sua GPU for Mali, não use pacotes para Adreno.

## Teste com um jogo

1. Na seção **Assets** do GitHub, instale o arquivo **.apk**. O app exige Android 8 ou superior. Alguns drivers exigem uma versão mais nova. Você não precisa de root nem de conta no GitHub.
2. Toque no globo para escolher o idioma. Se for a primeira vez, escolha <strong>Simples</strong>. Para comparar versões e acompanhar criadores, use <strong>Avançado</strong>. Para trocar o idioma depois, acesse <strong>Configurações → Aparência → Idioma</strong>.

<img src="images/pt-BR-mode.png" alt="Escolha do modo no celular" width="210">

No passo a passo do modo <strong>Avançado</strong>, abra <strong>Criadores</strong>, escolha quem seguir e toque em <strong>Pronto</strong>.

3. Escolha uma pasta que você consiga abrir no emulador. A partir do Android 10, <strong>Downloads → Driver Driver</strong> separa os arquivos por criador. Se o Android permitir, você também pode criar uma pasta em Documentos.
4. Confira a GPU e leia as notas do criador. Se estiver em dúvida, mantenha o driver do sistema. Se for compatível, baixe um arquivo ZIP ou ADPKG e não descompacte.

<img src="images/pt-BR-home.png" alt="Versões filtradas por GPU em um console portátil" width="710">

## Teste um driver e volte ao anterior se precisar

Quando terminar de baixar, toque em <strong>Ver como instalar</strong>. No modo avançado, abra <strong>Meus drivers → Guia de instalação</strong>. Anote o driver atual. Nas configurações gráficas do jogo dentro do emulador, procure **Driver da GPU** ou **Driver manager**. Importe e selecione o arquivo. Reinicie o jogo e teste a mesma cena.

Se o jogo não tiver um menu de drivers, veja as configurações gráficas gerais do emulador. As mudanças podem afetar outros jogos.

<img src="images/pt-BR-install.png" alt="Confira a pasta e o nome do arquivo antes de abrir o emulador" width="710">

Se piorar, feche o jogo, escolha **Sistema**, **Padrão** ou o último driver que funcionou e abra o jogo de novo. O driver do Android continua intacto.

<img src="images/pt-BR-recover.png" alt="Volte ao último driver que funcionou" width="710">

## Acompanhe um criador

No modo <strong>Avançado</strong>, conclua o passo a passo ou toque em <strong>Pular</strong>. Abra <strong>Drivers → Criadores → Adicionar</strong> e toque em <strong>Continuar</strong> se aparecer. Cole o link do repositório público do GitHub ou digite `autor/repositório` e toque em <strong>Adicionar fonte</strong>. Procure os drivers em **Releases**. Evite os arquivos de código-fonte gerados pelo GitHub.

## [Eden Autopilot (beta)](../eden-preview.md)

<strong>Avançado → Jogos → Eden Autopilot (beta)</strong>

Este recurso opcional requer o Android 11 ou superior e a versão padrão do Eden 0.2.1 para Android. Com sua permissão, o Driver Driver verifica e copia o ZIP do driver. Você escolhe o driver de cada jogo no Eden. Se algo der errado, toque no ícone de inseto.

<img src="images/pt-BR-autopilot.png" alt="Eden Autopilot (beta) · Testar o Autopilot · Agora não · Relatar um problema" width="710">

**[Relatar um problema](https://github.com/chosen-man/driver-driver/issues/new)** · Informe a GPU, a versão do Android, o emulador, o jogo e o nome do arquivo. Não envie códigos, dados pessoais ou arquivos privados.
