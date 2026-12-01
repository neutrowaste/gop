# GOP Campo

App Android para o gestor tratar ocorrências no local, usando a mesma API do painel web.

Nesta versão: login, lista (data, setor, tipo e status) e relato com `RESOLVIDA` ou `JUSTIFICADA`. Se o módulo Monitoramento estiver liberado, o detalhe mostra a última posição do ativo e abre a navegação do aparelho.

## Desenvolvimento

A URL padrão aponta para a API na máquina host, vista pelo emulador Android:

```powershell
cd app
flutter run
```

No celular, na mesma rede da API local:

```powershell
flutter run --dart-define=API_BASE_URL=http://192.168.0.10:8080/api
```

Troque o IP pelo da máquina. HTTP sem TLS só funciona no build de debug.

## APK de teste

O arquivo aponta para o mesmo domínio HTTPS do painel (`/api` já é encaminhado pelo Nginx). Não publica na loja.

```powershell
flutter build apk --release --dart-define=API_BASE_URL=https://SEU_DOMINIO/api
```

O APK fica em `build/app/outputs/flutter-apk/app-release.apk`. Sem `android/key.properties`, ele é assinado com a chave de debug, o bastante para instalar à mão. O aparelho precisa permitir instalação de origem desconhecida.

Para uma chave própria:

```powershell
keytool -genkey -v -keystore android/upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Crie `android/key.properties` (não vai para o git):

```properties
storePassword=SENHA
keyPassword=SENHA
keyAlias=upload
storeFile=../upload-keystore.jks
```

O filtro "hoje" usa a data local do aparelho, como o painel. O motor que abre o GPS em silêncio usa o dia UTC da escala. Perto da meia-noite em Brasília os dois dias podem não coincidir.

A pasta `ios/` existe para a App Store depois que o Android for validado. Esta entrega não configura loja.
