package br.com.aprovatrack.planning.application;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.*;
import java.sql.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class StudyPlanService {
    private final JdbcTemplate jdbc;
    public StudyPlanService(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public record Item(UUID id,UUID goalId,UUID contestId,UUID contentId,UUID reviewId,LocalDate plannedDate,int plannedMinutes,
        String activityKind,BigDecimal priorityScore,String rationale,int sequenceOrder,String goalTitle,String contentTitle,String contestName){}
    public record Plan(UUID id,LocalDate weekStart,LocalDate weekEnd,int versionNumber,String status,String generationReason,
        UUID previousPlanId,int bufferPercent,int weeklyCapacityMinutes,int plannedMinutes,Instant generatedAt,Instant approvedAt,List<Item> items){}
    public record GenerateRequest(LocalDate weekStart){}
    public record UpdateItemRequest(LocalDate plannedDate,Integer plannedMinutes,Integer sequenceOrder){}

    private record Interval(int start,int end){}
    private record Candidate(UUID goalId,UUID contestId,UUID contentId,String goalTitle,String contentTitle,String contestName,
        String goalType,BigDecimal remaining,BigDecimal score,String rationale){}
    private record Availability(int buffer,int weeklyMax,int dailyMax,int weeklyCapacity,Map<LocalDate,Integer> dailyCapacity){}

    @Transactional
    public Plan generate(UUID owner,LocalDate weekStart){
        validateWeek(weekStart);
        jdbc.queryForObject("SELECT id FROM app.user_account WHERE id=? FOR UPDATE",UUID.class,owner);
        Availability availability=availability(owner,weekStart);
        List<Candidate> candidates=candidates(owner,weekStart);
        UUID previous=jdbc.query("""
            SELECT id FROM app.study_plan WHERE owner_id=? AND week_start=? ORDER BY version_number DESC LIMIT 1
            """,(r,n)->r.getObject(1,UUID.class),owner,weekStart).stream().findFirst().orElse(null);
        int version=jdbc.queryForObject("SELECT COALESCE(MAX(version_number),0)+1 FROM app.study_plan WHERE owner_id=? AND week_start=?",Integer.class,owner,weekStart);
        UUID planId=UUID.randomUUID();Timestamp now=Timestamp.from(Instant.now());
        jdbc.update("""
            INSERT INTO app.study_plan(id,owner_id,week_start,week_end,version_number,status,generation_reason,previous_plan_id,
              buffer_percent,weekly_capacity_minutes,planned_minutes,generated_at,created_at)
            VALUES (?,?,?,?,?,'DRAFT',?,?,?, ?,0,?,?)
            """,planId,owner,weekStart,weekStart.plusDays(6),version,previous==null?"INITIAL":"REPLAN",previous,
            availability.buffer(),availability.weeklyCapacity(),now,now);

        Map<LocalDate,Integer> used=new HashMap<>();Map<LocalDate,Integer> order=new HashMap<>();
        int total=0;int weeklyRemaining=availability.weeklyCapacity();
        // Revisões pendentes entram como blocos de 25 minutos, preservando o vínculo original.
        List<Map<String,Object>> reviews=jdbc.query("""
            SELECT r.id,r.content_id,r.due_date,c.name content_name,
              COALESCE(source.contest_id,(SELECT sg.contest_id FROM app.study_goal sg
                WHERE sg.owner_id=r.owner_id AND sg.content_id=r.content_id AND sg.status='ACTIVE'
                ORDER BY sg.created_at LIMIT 1)) contest_id,
              COALESCE(co.name,'') contest_name,COALESCE(co.strategic_priority,3) contest_priority,
              COALESCE((SELECT MAX(COALESCE(m.importance_weight,ni.weight,1))
                FROM app.notice_item_content_mapping m
                JOIN app.notice_item ni ON ni.id=m.notice_item_id AND ni.version_id=m.notice_version_id AND ni.owner_id=m.owner_id
                JOIN app.notice_version nv ON nv.id=m.notice_version_id AND nv.owner_id=m.owner_id AND nv.status='PUBLISHED'
                JOIN app.notice n ON n.id=nv.notice_id AND n.owner_id=nv.owner_id
                JOIN app.contest pc ON pc.id=n.contest_id AND pc.owner_id=n.owner_id AND pc.is_primary=TRUE
                WHERE m.owner_id=r.owner_id AND m.content_id=r.content_id AND m.mapping_status='CONFIRMED'),1) importance
            FROM app.study_review r
            JOIN app.learning_content c ON c.id=r.content_id AND c.owner_id=r.owner_id
            LEFT JOIN app.study_activity source ON source.id=r.source_activity_id AND source.owner_id=r.owner_id
            LEFT JOIN app.contest co ON co.id=COALESCE(source.contest_id,(SELECT sg.contest_id FROM app.study_goal sg
                WHERE sg.owner_id=r.owner_id AND sg.content_id=r.content_id AND sg.status='ACTIVE'
                ORDER BY sg.created_at LIMIT 1)) AND co.owner_id=r.owner_id
            WHERE r.owner_id=? AND r.status IN ('PENDING','POSTPONED') AND r.due_date<=?
              AND NOT EXISTS (SELECT 1 FROM app.study_plan_item pi
                JOIN app.study_plan pp ON pp.id=pi.plan_id AND pp.owner_id=pi.owner_id
                WHERE pi.owner_id=r.owner_id AND pi.review_id=r.id AND pp.status='APPROVED')
              AND NOT EXISTS (SELECT 1 FROM app.study_activity sa
                WHERE sa.owner_id=r.owner_id AND sa.review_id=r.id)
            ORDER BY r.due_date,contest_priority DESC,importance DESC,r.created_at
            """,(rs,n)->{
                Map<String,Object> m=new HashMap<>();
                m.put("id",rs.getObject("id",UUID.class));m.put("contentId",rs.getObject("content_id",UUID.class));
                m.put("dueDate",rs.getObject("due_date",LocalDate.class));m.put("title",rs.getString("content_name"));
                m.put("contestId",rs.getObject("contest_id",UUID.class));m.put("contestName",rs.getString("contest_name"));
                m.put("priority",rs.getInt("contest_priority")*20+rs.getBigDecimal("importance").doubleValue()*10);
                return m;
            },owner,weekStart.plusDays(6));
        for(Map<String,Object> review:reviews){
            if(weeklyRemaining<25)break;
            LocalDate due=(LocalDate)review.get("dueDate");
            LocalDate day=due.isBefore(weekStart)?weekStart:due;
            if(day.isAfter(weekStart.plusDays(6)))continue;
            int dayRemaining=availability.dailyCapacity().getOrDefault(day,0)-used.getOrDefault(day,0);
            if(dayRemaining<25)continue;
            int sequence=order.merge(day,1,Integer::sum)-1;
            String rationale="Revisão "+(due.isBefore(weekStart)?"vencida":"agendada")+" para "+due+
                "; prioridade estratégica e importância do edital consideradas. Bloco de 25 minutos.";
            jdbc.update("""
                INSERT INTO app.study_plan_item(id,owner_id,plan_id,goal_id,contest_id,content_id,review_id,
                  planned_date,planned_minutes,activity_kind,priority_score,rationale,sequence_order,
                  goal_title_snapshot,content_title_snapshot,contest_name_snapshot,created_at)
                VALUES(?,?,?,NULL,?,?,?, ?,25,'REVIEW',?,?,?,NULL,?,?,now())
                """,UUID.randomUUID(),owner,planId,review.get("contestId"),review.get("contentId"),review.get("id"),
                day,BigDecimal.valueOf((double)review.get("priority")+Math.max(0,7L*ChronoUnit.DAYS.between(due,weekStart))),
                rationale,sequence,review.get("title"),review.get("contestName"));
            weeklyRemaining-=25;total+=25;used.merge(day,25,Integer::sum);
        }
        List<Candidate> queue=new ArrayList<>(candidates);
        // Round-robin: cada dia recebe blocos de candidatos diferentes antes de repetir o ciclo.
        for(LocalDate day=weekStart;!day.isAfter(weekStart.plusDays(6))&&weeklyRemaining>=25;day=day.plusDays(1)){
            int dayRemaining=availability.dailyCapacity().getOrDefault(day,0);
            while(dayRemaining>=25&&weeklyRemaining>=25){
                boolean allocated=false;
                for(int i=0;i<queue.size();i++){
                    Candidate c=queue.get(i);
                    if(c.remaining().compareTo(BigDecimal.valueOf(25))<0)continue;
                    int block=Math.min(50,Math.min(dayRemaining,weeklyRemaining));
                    if(block>=50)block=50;else if(block>=25)block=25;else continue;
                    if(c.remaining().compareTo(BigDecimal.valueOf(block))<0)block=25;
                    if(c.remaining().compareTo(BigDecimal.valueOf(block))<0)continue;
                    String kind=switch(c.goalType()){case "CONTENT"->"THEORY";case "ACTIVITY"->"QUESTIONS";default->"THEORY";};
                    String rationale=c.rationale()+" Bloco sugerido de "+block+" minutos; a meta não representa domínio do conteúdo.";
                    jdbc.update("""
                        INSERT INTO app.study_plan_item(id,owner_id,plan_id,goal_id,contest_id,content_id,planned_date,planned_minutes,
                          activity_kind,priority_score,rationale,sequence_order,goal_title_snapshot,content_title_snapshot,contest_name_snapshot,created_at)
                        VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,now())
                        """,UUID.randomUUID(),owner,planId,c.goalId(),c.contestId(),c.contentId(),day,block,kind,c.score(),rationale,
                        order.merge(day,1,Integer::sum)-1,c.goalTitle(),c.contentTitle(),c.contestName());
                    queue.set(i,new Candidate(c.goalId(),c.contestId(),c.contentId(),c.goalTitle(),c.contentTitle(),c.contestName(),
                        c.goalType(),c.remaining().subtract(BigDecimal.valueOf(block)),c.score(),c.rationale()));
                    dayRemaining-=block;weeklyRemaining-=block;total+=block;used.merge(day,block,Integer::sum);allocated=true;break;
                }
                if(!allocated)break;
            }
        }
        jdbc.update("UPDATE app.study_plan SET planned_minutes=? WHERE owner_id=? AND id=?",total,owner,planId);
        return get(owner,planId);
    }

    @Transactional(readOnly=true)
    public List<Plan> list(UUID owner,LocalDate weekStart){
        if(weekStart==null)throw bad("weekStart is required");
        return jdbc.query("SELECT id FROM app.study_plan WHERE owner_id=? AND week_start=? ORDER BY version_number DESC",
            (r,n)->get(owner,r.getObject(1,UUID.class)),owner,weekStart);
    }
    @Transactional(readOnly=true)
    public Plan get(UUID owner,UUID id){
        Map<String,Object> p=jdbc.query("""
            SELECT id,week_start,week_end,version_number,status,generation_reason,previous_plan_id,buffer_percent,
              weekly_capacity_minutes,planned_minutes,generated_at,approved_at
            FROM app.study_plan WHERE owner_id=? AND id=?
            """,r->{if(!r.next())return null;Map<String,Object> m=new HashMap<>();for(String k:List.of("id","week_start","week_end","version_number","status","generation_reason","previous_plan_id","buffer_percent","weekly_capacity_minutes","planned_minutes"))m.put(k, k.equals("week_start") || k.equals("week_end") ? r.getDate(k).toLocalDate() : r.getObject(k));m.put("generated_at",r.getTimestamp("generated_at"));m.put("approved_at",r.getTimestamp("approved_at"));return m;},owner,id);
        if(p==null)throw notFound("Study plan not found");
        List<Item> items=jdbc.query("""
            SELECT id,goal_id,contest_id,content_id,review_id,planned_date,planned_minutes,activity_kind,priority_score,rationale,
              sequence_order,goal_title_snapshot,content_title_snapshot,contest_name_snapshot
            FROM app.study_plan_item WHERE owner_id=? AND plan_id=? ORDER BY planned_date,sequence_order,id
            """,(r,n)->new Item(r.getObject("id",UUID.class),r.getObject("goal_id",UUID.class),r.getObject("contest_id",UUID.class),
                r.getObject("content_id",UUID.class),r.getObject("review_id",UUID.class),r.getDate("planned_date").toLocalDate(),r.getInt("planned_minutes"),
                r.getString("activity_kind"),r.getBigDecimal("priority_score"),r.getString("rationale"),r.getInt("sequence_order"),
                r.getString("goal_title_snapshot"),r.getString("content_title_snapshot"),r.getString("contest_name_snapshot")),owner,id);
        Timestamp approved=(Timestamp)p.get("approved_at");
        return new Plan((UUID)p.get("id"),(LocalDate)p.get("week_start"),(LocalDate)p.get("week_end"),((Number)p.get("version_number")).intValue(),
            (String)p.get("status"),(String)p.get("generation_reason"),(UUID)p.get("previous_plan_id"),((Number)p.get("buffer_percent")).intValue(),
            ((Number)p.get("weekly_capacity_minutes")).intValue(),((Number)p.get("planned_minutes")).intValue(),
            ((Timestamp)p.get("generated_at")).toInstant(),approved==null?null:approved.toInstant(),items);
    }

    @Transactional
    public Plan updateItem(UUID owner,UUID planId,UUID itemId,LocalDate date,Integer minutes,Integer sequence){
        Plan plan=get(owner,planId);ensureDraft(plan);
        if(date==null||date.isBefore(plan.weekStart())||date.isAfter(plan.weekEnd()))throw bad("Item date must fall within the plan week");
        if(minutes==null||minutes<25||minutes>90)throw bad("Planned duration must be between 25 and 90 minutes");
        int changed=jdbc.update("""
            UPDATE app.study_plan_item SET planned_date=?,planned_minutes=?,sequence_order=COALESCE(?,sequence_order)
            WHERE owner_id=? AND plan_id=? AND id=?
            """,date,minutes,sequence,owner,planId,itemId);
        if(changed==0)throw notFound("Study plan item not found");
        validatePlanCapacity(owner,planId,plan);
        recalculateTotal(owner,planId);
        return get(owner,planId);
    }
    @Transactional
    public void deleteItem(UUID owner,UUID planId,UUID itemId){
        Plan plan=get(owner,planId);ensureDraft(plan);
        int n=jdbc.update("DELETE FROM app.study_plan_item WHERE owner_id=? AND plan_id=? AND id=?",owner,planId,itemId);
        if(n==0)throw notFound("Study plan item not found");
        recalculateTotal(owner,planId);
    }
    @Transactional
    public Plan approve(UUID owner,UUID planId){
        Plan p=get(owner,planId);ensureDraft(p);
        if(p.items().isEmpty())throw bad("An empty study plan cannot be approved");
        validatePlanCapacity(owner,planId,p);
        int changed=jdbc.update("UPDATE app.study_plan SET status='APPROVED',approved_at=now() WHERE owner_id=? AND id=? AND status='DRAFT'",owner,planId);
        if(changed==0)throw new ResponseStatusException(HttpStatus.CONFLICT,"Plan is no longer a draft");
        return get(owner,planId);
    }

    private Availability availability(UUID owner,LocalDate monday){
        Map<String,Object> settings=jdbc.query("SELECT weekly_max_minutes,daily_max_minutes,buffer_percent FROM app.study_availability_setting WHERE owner_id=?",
            r->{if(!r.next())return null;return Map.of("weekly",r.getInt(1),"daily",r.getInt(2),"buffer",r.getInt(3));},owner);
        if(settings==null||((int)settings.get("weekly"))<=0||((int)settings.get("daily"))<=0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Configure os limites semanal e diário antes de gerar o planejamento.");
        int weekly=(int)settings.get("weekly"),daily=(int)settings.get("daily"),buffer=(int)settings.get("buffer");
        List<WindowRow> windows=jdbc.query("SELECT day_of_week,start_time,end_time,preference FROM app.availability_window WHERE owner_id=?",
            (r,n)->new WindowRow(r.getInt(1),r.getTime(2).toLocalTime(),r.getTime(3).toLocalTime(),r.getString(4)),owner);
        if(windows.isEmpty())throw new ResponseStatusException(HttpStatus.CONFLICT,"Cadastre ao menos uma janela de disponibilidade antes de gerar o planejamento.");
        Set<Integer> rests=new HashSet<>(jdbc.query("SELECT day_of_week FROM app.availability_rest_day WHERE owner_id=?",(r,n)->r.getInt(1),owner));
        List<ExceptionRow> exceptions=jdbc.query("SELECT exception_date,exception_type,start_time,end_time FROM app.availability_exception WHERE owner_id=? AND exception_date BETWEEN ? AND ?",
            (r,n)->new ExceptionRow(r.getObject(1,LocalDate.class),r.getString(2),r.getTime(3)==null?null:r.getTime(3).toLocalTime(),r.getTime(4)==null?null:r.getTime(4).toLocalTime()),
            owner,monday,monday.plusDays(6));
        Map<LocalDate,Integer> dailyCapacity=new LinkedHashMap<>();int weeklyCapacity=0;
        for(int d=0;d<7;d++){
            LocalDate date=monday.plusDays(d);int dow=date.getDayOfWeek().getValue();
            if(rests.contains(dow)){dailyCapacity.put(date,0);continue;}
            List<Interval> intervals=new ArrayList<>();
            for(WindowRow w:windows)if(w.day()==dow&&!w.preference().equals("PROHIBITED"))
                intervals.add(new Interval(minute(w.start()),minute(w.end())));
            for(ExceptionRow e:exceptions)if(e.date().equals(date)){
                if(e.type().equals("UNAVAILABLE")){
                    if(e.start()==null)intervals.clear();else intervals=subtract(intervals,new Interval(minute(e.start()),minute(e.end())));
                }else intervals.add(new Interval(minute(e.start()),minute(e.end())));
            }
            int raw=merge(intervals).stream().mapToInt(i->i.end()-i.start()).sum();
            int usable=Math.min(daily,raw)*(100-buffer)/100;
            dailyCapacity.put(date,usable);weeklyCapacity+=usable;
        }
        weeklyCapacity=Math.min(weekly*(100-buffer)/100,weeklyCapacity);
        int remaining=weeklyCapacity;
        // Ajusta o último dia quando o teto semanal for menor que a soma diária.
        for(LocalDate date:dailyCapacity.keySet()){int value=Math.min(dailyCapacity.get(date),remaining);dailyCapacity.put(date,value);remaining-=value;}
        return new Availability(buffer,weekly,daily,weeklyCapacity,dailyCapacity);
    }
    private record WindowRow(int day,LocalTime start,LocalTime end,String preference){}
    private record ExceptionRow(LocalDate date,String type,LocalTime start,LocalTime end){}
    private int minute(LocalTime t){return t.getHour()*60+t.getMinute();}
    private List<Interval> merge(List<Interval> input){
        List<Interval> sorted=input.stream().filter(i->i.end()>i.start()).sorted(Comparator.comparingInt(Interval::start)).toList();
        List<Interval> out=new ArrayList<>();for(Interval i:sorted){if(out.isEmpty()||i.start()>out.get(out.size()-1).end())out.add(i);
            else{Interval last=out.remove(out.size()-1);out.add(new Interval(last.start(),Math.max(last.end(),i.end())));}}return out;
    }
    private List<Interval> subtract(List<Interval> input,Interval cut){
        List<Interval> out=new ArrayList<>();for(Interval i:input){if(cut.end()<=i.start()||cut.start()>=i.end())out.add(i);
            else{if(cut.start()>i.start())out.add(new Interval(i.start(),cut.start()));if(cut.end()<i.end())out.add(new Interval(cut.end(),i.end()));}}return out;
    }
    private List<Candidate> candidates(UUID owner,LocalDate monday){
        return jdbc.query("""
            SELECT g.id,g.contest_id,g.content_id,g.title,g.goal_type,g.target_value,
              COALESCE(SUM(CASE WHEN g.goal_type IN ('TIME','CONTENT','ACTIVITY') THEN p.measured_value ELSE 0 END),0) progress,
              c.name content_name,co.name contest_name,COALESCE(co.strategic_priority,3) contest_priority,
              COALESCE((SELECT MAX(COALESCE(m.importance_weight,ni.weight,1)) FROM app.notice_item_content_mapping m
                JOIN app.notice_item ni ON ni.id=m.notice_item_id AND ni.version_id=m.notice_version_id AND ni.owner_id=m.owner_id
                JOIN app.notice_version nv ON nv.id=m.notice_version_id AND nv.owner_id=m.owner_id AND nv.status='PUBLISHED'
                JOIN app.notice n ON n.id=nv.notice_id AND n.owner_id=nv.owner_id
                JOIN app.contest pc ON pc.id=n.contest_id AND pc.owner_id=n.owner_id AND pc.is_primary=TRUE
                WHERE m.owner_id=g.owner_id AND m.content_id=g.content_id AND m.mapping_status='CONFIRMED'),1) importance
            FROM app.study_goal g
            JOIN app.learning_content c ON c.id=g.content_id AND c.owner_id=g.owner_id AND c.archived_at IS NULL
            LEFT JOIN app.contest co ON co.id=g.contest_id AND co.owner_id=g.owner_id
            LEFT JOIN app.study_goal_progress p ON p.goal_id=g.id AND p.owner_id=g.owner_id
            WHERE g.owner_id=? AND g.archived_at IS NULL AND g.status='ACTIVE' AND g.content_id IS NOT NULL
              AND g.goal_type IN ('TIME','CONTENT','ACTIVITY') AND g.start_date<=? AND g.end_date>=?
              AND NOT EXISTS (SELECT 1 FROM app.study_goal child WHERE child.owner_id=g.owner_id AND child.parent_goal_id=g.id
                AND child.status='ACTIVE' AND child.archived_at IS NULL)
            GROUP BY g.id,c.name,co.name,co.strategic_priority
            ORDER BY contest_priority DESC,importance DESC,g.start_date,g.title
            """,(r,n)->{
                String type=r.getString("goal_type");BigDecimal target=r.getBigDecimal("target_value");
                BigDecimal progress=r.getBigDecimal("progress");
                BigDecimal demand=target.subtract(progress).max(BigDecimal.ZERO);
                if(!type.equals("TIME"))demand=demand.multiply(BigDecimal.valueOf(50));
                int cp=r.getInt("contest_priority");BigDecimal importance=r.getBigDecimal("importance");
                BigDecimal score=BigDecimal.valueOf(cp*20L).add(importance.multiply(BigDecimal.TEN));
                UUID contest=r.getObject("contest_id",UUID.class);
                String rationale="Prioridade calculada por prioridade estratégica do concurso ("+cp+"/5) e importância confirmada do edital ("+importance+").";
                return new Candidate(r.getObject("id",UUID.class),contest,r.getObject("content_id",UUID.class),r.getString("title"),
                    r.getString("content_name"),r.getString("contest_name"),type,demand,score,rationale);
            },owner,monday.plusDays(6),monday);
    }
    private void validatePlanCapacity(UUID owner,UUID planId,Plan p){
        Availability a=availability(owner,p.weekStart());
        Map<LocalDate,Integer> daily=jdbc.query("SELECT planned_date,SUM(planned_minutes) FROM app.study_plan_item WHERE owner_id=? AND plan_id=? GROUP BY planned_date",
            rs->{Map<LocalDate,Integer> m=new HashMap<>();while(rs.next())m.put(rs.getObject(1,LocalDate.class),rs.getInt(2));return m;},owner,planId);
        int total=daily.values().stream().mapToInt(Integer::intValue).sum();
        if(total>a.weeklyCapacity())throw bad("Items exceed the weekly capacity after applying the availability buffer");
        for(var e:daily.entrySet())if(e.getValue()>a.dailyCapacity().getOrDefault(e.getKey(),0))
            throw bad("Items exceed the available daily capacity on "+e.getKey());
    }
    private void recalculateTotal(UUID owner,UUID plan){jdbc.update("UPDATE app.study_plan SET planned_minutes=(SELECT COALESCE(SUM(planned_minutes),0) FROM app.study_plan_item WHERE owner_id=? AND plan_id=?) WHERE owner_id=? AND id=?",owner,plan,owner,plan);}
    private void ensureDraft(Plan p){if(!p.status().equals("DRAFT"))throw new ResponseStatusException(HttpStatus.CONFLICT,"Only draft plans can be changed");}
    private void validateWeek(LocalDate d){if(d==null||d.getDayOfWeek()!=DayOfWeek.MONDAY)throw bad("weekStart must be a Monday");}
    private ResponseStatusException bad(String m){return new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private EntityNotFoundException notFound(String m){return new EntityNotFoundException(m);}
}
