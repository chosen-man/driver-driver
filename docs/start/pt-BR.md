# Driver Driver para Android

[English](en.md) · [Español](es.md) · **Português (Brasil)** · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Encontre drivers de GPU para o seu emulador, acompanhe os criadores no GitHub e anote qual versão funcionou em cada jogo.

**[Baixar o APK mais recente](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Os menus da versão 0.9.3 estão em inglês. O APK instala o Driver Driver. O ZIP ou ADPKG é o arquivo que você escolhe no emulador.

## Preciso trocar o driver?

Se o jogo já roda bem e a imagem está boa, mantenha o driver do sistema. Se faltarem texturas ou o jogo fechar sozinho, outro driver pode ajudar. Confira se o emulador aceita drivers externos. O Turnip funciona em algumas GPUs Qualcomm Adreno. Se a sua GPU for Mali, não use pacotes para Adreno.

## Teste com um jogo

1. Na seção **Assets** do GitHub, instale o arquivo **.apk**. O app exige Android 8 ou superior. Alguns drivers exigem uma versão mais nova. Você não precisa de root nem de conta no GitHub.
2. Escolha **Simple** se for seu primeiro driver ou **Advanced** para comparar versões. O passo a passo usa os próprios botões do app. Toque em **Skip** para sair quando quiser.

<img src="../screenshots/guide/modes.png" alt="Escolha Simple ou Advanced" width="640">

3. Toque em **Choose a folder**. No seletor do Android, crie uma pasta chamada **Drivers** em Documentos. Abra a pasta e confirme em **Usar esta pasta** e **Permitir**.
4. Confira a GPU e leia as notas do criador. Se estiver em dúvida, mantenha o driver do sistema. Se for compatível, baixe um arquivo ZIP ou ADPKG e não descompacte.

<img src="../screenshots/guide/simple-start.png" alt="Escolha a pasta para os arquivos de driver" width="640">

## Teste um driver e volte ao anterior se precisar

Quando terminar de baixar, toque em **Show install steps**. No modo avançado, abra **My drivers → Install guide**. Anote o driver atual. Nas configurações gráficas do jogo dentro do emulador, procure **Driver da GPU** ou **Driver manager**. Importe e selecione o arquivo. Reinicie o jogo e teste a mesma cena.

<img src="../screenshots/guide/install.png" alt="Confira a pasta e o nome do arquivo antes de abrir o emulador" width="640">

Se piorar, feche o jogo, escolha **Sistema**, **Padrão** ou o último driver que funcionou e abra o jogo de novo. O driver do Android continua intacto.

<img src="../screenshots/guide/switch-back.png" alt="Volte ao último driver que funcionou" width="640">

## Acompanhe um criador

No modo **Advanced**, conclua o passo a passo ou toque em **Skip**. Abra **Drivers → Creators → Add own** e toque em **Continue** se aparecer. Cole o link do repositório público do GitHub ou digite `autor/repositório` e toque em **Add source**. Procure os drivers em **Releases**. Evite os arquivos de código-fonte gerados pelo GitHub.

**[Relatar um problema](https://github.com/chosen-man/driver-driver/issues/new)** · Informe a GPU, a versão do Android, o emulador, o jogo e o nome do arquivo. Não envie códigos, dados pessoais ou arquivos privados.
