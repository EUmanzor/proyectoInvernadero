
#include <Wire.h>
#include <LiquidCrystal_I2C.h>
#include <DHT.h>
#include <SoftwareSerial.h>
#include <EEPROM.h>

LiquidCrystal_I2C lcd(0x27, 16, 2);

#define DHTPIN 2
#define DHTTYPE DHT11
DHT dht(DHTPIN, DHTTYPE);

const int pinSensorHumedad = A0;
const int pinBomba = 3;
const int pinVentilador = 4;

const int botonBomba = 5;
const int botonVentilador = 6;
const int botonAuto = 7;

bool modoAutomatico = true;
bool estadoBomba = false;
bool estadoVentilador = false;

int tempUmbral = 28;
int humedadUmbral = 30;

SoftwareSerial bluetooth(9, 10);

char rxBT[48], rxUSB[48]; byte nBT=0,nUSB=0; bool overflowBT=false,overflowUSB=false;
byte checksum(const char* p) { byte x=0; while(*p) x ^= (byte)*p++; return x; }
// Valida y aplica las órdenes recibidas.
void command(char* p) {
  char* star=strchr(p,'*'); if(!star || strlen(star+1)!=2 || !isxdigit(star[1]) || !isxdigit(star[2])) return;
  *star=0; if(checksum(p)!=strtoul(star+1,NULL,16)) return;
  if(!strcmp(p,"A")) modoAutomatico=true;
  else if(!strcmp(p,"M")) modoAutomatico=false;
  else if(!strcmp(p,"V:0") || !strcmp(p,"V:1")) { modoAutomatico=false; estadoVentilador=p[2]=='1'; }
  else if(!strcmp(p,"B:0") || !strcmp(p,"B:1")) { modoAutomatico=false; estadoBomba=p[2]=='1'; }
  else if((p[0]=='T'||p[0]=='H') && p[1]==':' && isdigit(p[2])) {
    char* end; long v=strtol(p+2,&end,10); if(*end) return;
    if(p[0]=='T' && v>=20 && v<=40) { tempUmbral=v; EEPROM.update(0,v); }
    if(p[0]=='H' && v>=0 && v<=100) { humedadUmbral=v; EEPROM.update(1,v); }
  }
}
// Acumula caracteres hasta recibir una trama completa.
void receive(Stream& port,char* buf,byte& n,bool& overflow) {
  for(byte i=0;i<32 && port.available();i++) {
    char c=port.read(); if(c=='\r') continue;
    if(c=='\n') { if(!overflow) { buf[n]=0; command(buf); } n=0; overflow=false; }
    else if(n<47 && !overflow) buf[n++]=c; else overflow=true;
  }
}
// Envía las mediciones y estados a Android.
void sendFrame(float t,int h) {
  char ts[12], payload[96]; if(isnan(t)) strcpy(ts,"NA"); else dtostrf(t,1,1,ts);
  snprintf(payload,sizeof(payload),"TEMP:%s;HUM:%d;VENT:%d;BOMB:%d;AUTO:%d;TL:%d;HL:%d",ts,h,estadoVentilador,estadoBomba,modoAutomatico,tempUmbral,humedadUmbral);
  byte x=checksum(payload); bluetooth.print(payload); bluetooth.print('*'); if(x<16) bluetooth.print('0'); bluetooth.println(x,HEX);
}
unsigned long lastSample=0; float temperatura=NAN; int humedadSueloPorc=0;
unsigned long lastButton[3]={0,0,0}; bool prevButton[3]={false,false,false};
// Gestiona los botones físicos sin esperas bloqueantes.
void buttons() {
  const int pins[]={botonBomba,botonVentilador,botonAuto};
  for(byte i=0;i<3;i++) { bool pressed=digitalRead(pins[i])==LOW;
    if(pressed && !prevButton[i] && millis()-lastButton[i]>=200) { lastButton[i]=millis(); if(i==0){modoAutomatico=false;estadoBomba=!estadoBomba;} else if(i==1){modoAutomatico=false;estadoVentilador=!estadoVentilador;} else modoAutomatico=true; }
    prevButton[i]=pressed;
  }
}
void setup() {
  Serial.begin(9600);
  bluetooth.begin(9600);
  dht.begin();

  pinMode(pinBomba, OUTPUT);
  pinMode(pinVentilador, OUTPUT);

  pinMode(botonBomba, INPUT_PULLUP);
  pinMode(botonVentilador, INPUT_PULLUP);
  pinMode(botonAuto, INPUT_PULLUP);

  digitalWrite(pinBomba, HIGH);
  digitalWrite(pinVentilador, HIGH);

  lcd.init();
  lcd.backlight();

  Serial.println("=== CONTROL AMBIENTAL LISTO ===");
  Serial.println("Comandos con checksum: A, M, V:0/1, B:0/1, T:valor, H:valor");
  byte t=EEPROM.read(0), h=EEPROM.read(1); if(t>=20 && t<=40) tempUmbral=t; if(h<=100) humedadUmbral=h;
}

// Mantiene el control local aunque se pierda Bluetooth.
void loop() {
  buttons(); receive(bluetooth,rxBT,nBT,overflowBT); receive(Serial,rxUSB,nUSB,overflowUSB);
  bool sample = lastSample==0 || millis()-lastSample>=2000;
  if(sample) { lastSample=millis(); temperatura=dht.readTemperature(); humedadSueloPorc=constrain(map(analogRead(pinSensorHumedad),1023,0,0,100),0,100); }

  if (modoAutomatico) {
    if (!isnan(temperatura)) {
      estadoVentilador = (temperatura > tempUmbral);
    } else estadoVentilador = false;
    estadoBomba = (humedadSueloPorc < humedadUmbral);
  }

  digitalWrite(pinBomba, estadoBomba ? LOW : HIGH);
  digitalWrite(pinVentilador, estadoVentilador ? LOW : HIGH);

  if(sample) {
  lcd.clear();
  lcd.setCursor(0, 0);
  lcd.print("T:");
  if (isnan(temperatura)) {
    lcd.print("--.-");
  } else {
    lcd.print(temperatura, 1);
  }
  lcd.print("C V:");
  lcd.print(estadoVentilador ? "ON " : "OFF");

  lcd.setCursor(13, 0);
  lcd.print(modoAutomatico ? "AUT" : "MAN");

  lcd.setCursor(0, 1);
  lcd.print("H:");
  lcd.print(humedadSueloPorc);
  lcd.print("% B:");
  lcd.print(estadoBomba ? "ON " : "OFF");

  sendFrame(temperatura,humedadSueloPorc);
  }
}
