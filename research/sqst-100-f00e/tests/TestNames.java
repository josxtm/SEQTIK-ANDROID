package org.mwave.seqtik.soundlab;
public class TestNames {
 public static void main(String[] args)throws Exception{
  String id="12345678-1234-1234-1234-123456789abc";
  String n=BackupTransfer.namedStem("Mi canción", "2026-12-28T15:00:00Z",id);
  if(!n.startsWith("Mi canción - 2026-12-28_15-00-00")||!BackupTransfer.backupStem(n)||!BackupTransfer.backupStem(id)||BackupTransfer.backupStem("../x"))throw new AssertionError(n);
  if(!BackupTransfer.projectName("Mi canción")||BackupTransfer.projectName("../x"))throw new AssertionError();
  if(!BackupTransfer.receiptId(("a".repeat(64)+"  "+id+".zip\n100\n").getBytes()).equals(id))throw new AssertionError();
  System.out.println("PASS names, UUID compatibility, rejection and receipt identity");
 }
}
