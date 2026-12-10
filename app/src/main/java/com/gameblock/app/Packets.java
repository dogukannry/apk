package com.gameblock.app;
import java.util.Arrays;
final class Packets {
    static int u16(byte[] b,int p){return ((b[p]&255)<<8)|(b[p+1]&255);}
    static void put16(byte[] b,int p,int x){b[p]=(byte)(x>>>8);b[p+1]=(byte)x;}
    static int header(byte[] b,int n){if(n<28||(b[0]&0xf0)!=0x40||b[9]!=17)return -1;int h=(b[0]&15)*4;int total=u16(b,2);if(h<20||total>n||total<h+20||(u16(b,6)&0x3fff)!=0||u16(b,h+2)!=53||b[16]!=10||(b[17]&255)!=111||b[18]!=0||b[19]!=2)return -1;int len=u16(b,h+4);if(len<20||h+len>total)return -1;return h;}
    static byte[] query(byte[] b,int h){return Arrays.copyOfRange(b,h+8,h+u16(b,h+4));}
    static int checksum(byte[] b,int start,int len){long sum=0;for(int i=0;i<len;i+=2){sum+=(b[start+i]&255)<<8;if(i+1<len)sum+=b[start+i+1]&255;}while((sum>>>16)!=0)sum=(sum&65535)+(sum>>>16);return (int)(~sum)&65535;}
    static byte[] response(byte[] req,int h,byte[] dns){byte[] b=new byte[28+dns.length];b[0]=0x45;put16(b,2,b.length);b[8]=64;b[9]=17;System.arraycopy(req,16,b,12,4);System.arraycopy(req,12,b,16,4);put16(b,10,checksum(b,0,20));put16(b,20,53);put16(b,22,u16(req,h));put16(b,24,dns.length+8);System.arraycopy(dns,0,b,28,dns.length);return b;}
}