# DauGiaTrucTuyen - He thong dau gia truc tuyen

## Mo hinh chay he thong

Project chay theo mo hinh Client-Server.

Khi demo hoac chay nhom:
- Chi mot may duoc chon lam SERVER chinh.
- Chi SERVER chinh chay MySQL local va MainServer.
- Chi SERVER chinh duoc truy cap database.
- Cac may khac chi chay JavaFX Client.
- Client ket noi toi SERVER chinh qua API_BASE_URL va WS_URL.
- Khong chay nhieu MainServer voi nhieu database local khac nhau trong cung mot phien demo vi du lieu se khong dong bo.

## Cau hinh SERVER chinh

May server chinh can co MySQL local va database auction_db.

PowerShell:
setx DB_URL "jdbc:mysql://localhost:3306/auction_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh"
setx DB_USERNAME "root"
setx DB_PASSWORD "password"

## Cau hinh CLIENT chay cung may server

setx API_BASE_URL "http://localhost:8080/api"
setx WS_URL "ws://localhost:8081"

## Cau hinh CLIENT chay tu may khac trong LAN

setx API_BASE_URL "http://SERVER_IP:8080/api"
setx WS_URL "ws://SERVER_IP:8081"

## Luu y

- Khong commit application.properties that neu file do chua mat khau local.
- Chi commit file mau application.properties.example.
- Client khong duoc truy cap database truc tiep.
- Database chi duoc truy cap tu Server.
