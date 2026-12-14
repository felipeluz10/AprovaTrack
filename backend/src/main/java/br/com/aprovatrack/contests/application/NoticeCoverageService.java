package br.com.aprovatrack.contests.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.util.UUID;

@Service
public class NoticeCoverageService {
    private final JdbcTemplate jdbc;
    public NoticeCoverageService(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private record Leaf(UUID id,UUID parentId,String text,String type,BigDecimal weight,int confirmed,int suggested,int rejected){}
    public record ItemCoverage(UUID itemId,UUID parentItemId,String originalText,String itemType,boolean leaf,
        int confirmedMappings,int suggestedMappings,int rejectedMappings,int leafCount,int mappedLeafCount,
        BigDecimal totalWeight,BigDecimal coveredWeight,BigDecimal percentage){}
    public record Coverage(UUID noticeVersionId,int totalLeafCount,int mappedLeafCount,BigDecimal totalWeight,
        BigDecimal coveredWeight,BigDecimal percentage,String weightingMethod,List<ItemCoverage> items){}
    public record NoticeCoverage(UUID noticeId,String noticeTitle,int versionNumber,Coverage coverage){}
    public record ContestCoverage(UUID contestId,List<NoticeCoverage> notices){}

    @Transactional(readOnly=true)
    public Coverage byVersion(UUID owner,UUID version){
        requireVersion(owner,version);
        List<Leaf> nodes=jdbc.query("""
          SELECT i.id,i.parent_item_id,i.original_text,i.item_type,i.weight,
            COUNT(m.id) FILTER (WHERE m.mapping_status='CONFIRMED') AS confirmed_count,
            COUNT(m.id) FILTER (WHERE m.mapping_status='SUGGESTED') AS suggested_count,
            COUNT(m.id) FILTER (WHERE m.mapping_status='REJECTED') AS rejected_count
          FROM app.notice_item i
          LEFT JOIN app.notice_item_content_mapping m ON m.notice_item_id=i.id AND m.notice_version_id=i.version_id AND m.owner_id=i.owner_id
          WHERE i.owner_id=? AND i.version_id=?
          GROUP BY i.id
          ORDER BY i.sequence_order,i.id
          """,(r,n)->new Leaf(r.getObject("id",UUID.class),r.getObject("parent_item_id",UUID.class),r.getString("original_text"),
            r.getString("item_type"),r.getBigDecimal("weight"),r.getInt("confirmed_count"),r.getInt("suggested_count"),r.getInt("rejected_count")),owner,version);
        if(nodes.isEmpty()) return new Coverage(version,0,0,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,"EQUAL_WEIGHT",List.of());
        Map<UUID,Leaf> byId=new LinkedHashMap<>();Map<UUID,List<Leaf>> children=new HashMap<>();
        for(Leaf node:nodes){byId.put(node.id(),node);if(node.parentId()!=null)children.computeIfAbsent(node.parentId(),k->new ArrayList<>()).add(node);}
        boolean hasOfficialLeafWeight=nodes.stream().filter(n->!children.containsKey(n.id())).anyMatch(n->n.weight()!=null);
        Map<UUID,BigDecimal> leafWeights=new HashMap<>();
        for(Leaf node:nodes)if(!children.containsKey(node.id()))leafWeights.put(node.id(),node.weight()==null?BigDecimal.ONE:node.weight());
        List<ItemCoverage> result=new ArrayList<>();
        for(Leaf node:nodes){
            List<Leaf> descendantLeaves=new ArrayList<>();collectLeaves(node,children,descendantLeaves);
            BigDecimal total=BigDecimal.ZERO,covered=BigDecimal.ZERO;int mapped=0;
            for(Leaf leaf:descendantLeaves){BigDecimal w=leafWeights.get(leaf.id());total=total.add(w);
                if(leaf.confirmed()>0){covered=covered.add(w);mapped++;}}
            BigDecimal percent=percentage(covered,total);
            result.add(new ItemCoverage(node.id(),node.parentId(),node.text(),node.type(),children.getOrDefault(node.id(),List.of()).isEmpty(),
                node.confirmed(),node.suggested(),node.rejected(),descendantLeaves.size(),mapped,total,covered,percent));
        }
        List<Leaf> leaves=nodes.stream().filter(n->!children.containsKey(n.id())).toList();
        BigDecimal total=leaves.stream().map(n->leafWeights.get(n.id())).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal covered=leaves.stream().filter(n->n.confirmed()>0).map(n->leafWeights.get(n.id())).reduce(BigDecimal.ZERO,BigDecimal::add);
        int mapped=(int)leaves.stream().filter(n->n.confirmed()>0).count();
        return new Coverage(version,leaves.size(),mapped,total,covered,percentage(covered,total),
            hasOfficialLeafWeight?"OFFICIAL_WEIGHT_WITH_UNIT_FALLBACK":"EQUAL_WEIGHT",List.copyOf(result));
    }
    @Transactional(readOnly=true)
    public ContestCoverage byContest(UUID owner,UUID contest){
        Integer exists=jdbc.queryForObject("SELECT COUNT(*) FROM app.contest WHERE owner_id=? AND id=? AND archived_at IS NULL",Integer.class,owner,contest);
        if(exists==null||exists==0)throw new EntityNotFoundException("Contest not found");
        List<UUID> notices=jdbc.query("SELECT id FROM app.notice WHERE owner_id=? AND contest_id=? ORDER BY title", (r,n)->r.getObject(1,UUID.class),owner,contest);
        List<NoticeCoverage> result=new ArrayList<>();
        for(UUID notice:notices){
            List<Map<String,Object>> rows=jdbc.queryForList("""
              SELECT id,version_number FROM app.notice_version WHERE owner_id=? AND notice_id=? AND status='PUBLISHED'
              ORDER BY version_number DESC LIMIT 1
              """,owner,notice);
            if(rows.isEmpty())continue;
            UUID version=(UUID)rows.get(0).get("id");int number=((Number)rows.get(0).get("version_number")).intValue();
            String title=jdbc.queryForObject("SELECT title FROM app.notice WHERE owner_id=? AND id=?",String.class,owner,notice);
            result.add(new NoticeCoverage(notice,title,number,byVersion(owner,version)));
        }
        return new ContestCoverage(contest,List.copyOf(result));
    }
    private void collectLeaves(Leaf node,Map<UUID,List<Leaf>> children,List<Leaf> output){
        List<Leaf> descendants=children.getOrDefault(node.id(),List.of());
        if(descendants.isEmpty()){output.add(node);return;}
        for(Leaf child:descendants)collectLeaves(child,children,output);
    }
    private BigDecimal percentage(BigDecimal covered,BigDecimal total){
        if(total.signum()==0)return BigDecimal.ZERO;
        return covered.multiply(BigDecimal.valueOf(100)).divide(total,2,RoundingMode.HALF_UP);
    }
    private void requireVersion(UUID owner,UUID version){
        Integer n=jdbc.queryForObject("SELECT COUNT(*) FROM app.notice_version WHERE owner_id=? AND id=?",Integer.class,owner,version);
        if(n==null||n==0)throw new EntityNotFoundException("Notice version not found");
    }
}
