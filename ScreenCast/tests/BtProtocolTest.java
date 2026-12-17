package com.datapublicm.screencast;
import java.io.*;
import java.util.*;
public class BtProtocolTest{
 public static void main(String[] args)throws Exception{
  ByteArrayOutputStream b=new ByteArrayOutputStream();BtProtocol.hello(b,"012345");BtProtocol.frame(new DataOutputStream(b),new byte[]{(byte)255,(byte)216,(byte)255,(byte)217});
  byte[] expected={83,67,66,84,49,48,49,50,51,52,53,0,0,0,4,(byte)255,(byte)216,(byte)255,(byte)217};
  if(!Arrays.equals(b.toByteArray(),expected))throw new AssertionError("Protocol mismatch");
  try{BtProtocol.hello(b,"123");throw new AssertionError();}catch(IOException ok){}
  try{BtProtocol.frame(new DataOutputStream(b),new byte[BtProtocol.MAX+1]);throw new AssertionError();}catch(IOException ok){}
  System.out.println("Bluetooth handshake, big-endian frame and limits passed");
 }
}