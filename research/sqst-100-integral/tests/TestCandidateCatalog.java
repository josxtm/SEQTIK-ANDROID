package org.mwave.seqtik.soundlab;
public class TestCandidateCatalog {
 public static void main(String[] args){
  var rows=CandidateCatalog.ROWS;
  if(rows.size()!=39||rows.stream().map(CandidateCatalog.Row::id).distinct().count()!=39)throw new AssertionError("inventory");
  if(rows.stream().anyMatch(x->x.selectable()))throw new AssertionError("unadmitted motor selectable");
  if(rows.stream().filter(x->x.status().equals("ARM64_CORE_LINKED")).count()!=1||rows.stream().filter(x->x.status().equals("ARM64_OBJECT_ONLY")).count()!=2||rows.stream().filter(x->x.status().equals("BLOCKED_JIELI")).count()!=2)throw new AssertionError("evidence classification");
  System.out.println("PASS catalog 39 distinct candidates, none selectable; 5 prioritized pinned build statuses");
 }
}
