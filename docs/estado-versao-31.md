# SOBRE ANGOLA — estado da versão 31

Este registo acompanha a versão candidata na branch `experiencia-molduras-categorias-2026-12-04`.

## Configuração Android
- `versionCode`: 31
- `versionName`: 0.31.0
- Pacote: `ao.isabelaugusto.sobreangola`
- `compileSdk` / `targetSdk`: 36
- Assinatura de lançamento: keystore permanente configurado pelos segredos do GitHub Actions

## Conteúdo e funcionalidades confirmadas no código-fonte
- 256 perguntas distribuídas por 10 categorias.
- Galeria de medalhas, troféus e títulos de categoria.
- Molduras de domínio distintas por categoria.
- Progresso de categorias e conquistas guardado localmente.
- Abertura animada da Palanca Negra.
- Três ajudas: 50/50, saltar pergunta e +15 segundos; ajudas seguintes dependem de anúncio recompensado concluído.
- Sem botão de dicas.
- Temporizador de 15 segundos sem revelar a resposta quando termina.
- Consentimento e opções de privacidade UMP, com IDs reais do AdMob.

## Critérios antes de publicar
1. Gerar APK de lançamento e AAB a partir deste commit.
2. Confirmar que a assinatura do APK corresponde à chave permanente já usada no telefone.
3. Instalar como atualização, sem desinstalar a versão atual.
4. Testar jogo, anúncios, consentimento, galeria, gravação de progresso e saída.
5. Só depois considerar o AAB pronto para envio à Play Store.

Este documento não declara que os testes em dispositivo já foram concluídos.