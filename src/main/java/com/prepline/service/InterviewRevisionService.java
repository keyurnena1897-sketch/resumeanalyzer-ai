package com.prepline.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.prepline.model.entity.AppUser;
import com.prepline.model.entity.Resume;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Creates a concise, resume-grounded interview revision PDF with no manual prompt required. */
@Service
public class InterviewRevisionService {
    private static final PDFont REGULAR = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDFont BOLD = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private final ResumeService resumeService;
    private final CohereClient cohereClient;

    public InterviewRevisionService(ResumeService resumeService, CohereClient cohereClient) {
        this.resumeService = resumeService;
        this.cohereClient = cohereClient;
    }

    public RevisionFile generate(AppUser user, Long resumeId) {
        Resume resume = resumeService.findOwned(user, resumeId);
        RevisionGuide guide = cohereClient.generateJson(prompt(resume))
                .map(node -> parse(node, resume)).filter(RevisionGuide::useful).orElseGet(() -> fallback(resume));
        try (PDDocument pdf = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            try (Writer writer = new Writer(pdf)) { write(writer, guide); }
            pdf.save(output);
            return new RevisionFile(filename(resume.getOriginalFilename()), output.toByteArray());
        } catch (IOException ex) { throw new IllegalStateException("The interview revision PDF could not be generated."); }
    }

    private String prompt(Resume resume) {
        String source = resume.getRawText().length() > 11000 ? resume.getRawText().substring(0, 11000) : resume.getRawText();
        return "You are an interview-preparation strategist. Build a concise one-time revision guide based ONLY on this resume. "
                + "Do not claim the candidate lacks a skill. Instead identify areas an interviewer is likely to probe because they are central to the documented role, implied by the work, or need stronger evidence. "
                + "Return ONLY JSON: {\"profileSummary\":\"\",\"revisionTopics\":[{\"topic\":\"\",\"why\":\"\",\"reviewPoints\":[\"\",\"\"]}],\"likelyQuestions\":[\"up to 8 resume-specific questions\"],\"finalChecklist\":[\"up to 6 items\"]}. "
                + "Use factual, role-specific language; never invent projects, achievements, employers, or certifications.\nRESUME:\n" + source;
    }

    private RevisionGuide parse(JsonNode node, Resume resume) {
        String profile = text(node.path("profileSummary"), 600);
        List<Topic> topics = new ArrayList<>();
        JsonNode array = node.path("revisionTopics");
        if (array.isArray()) for (JsonNode item : array) {
            String topic = text(item.path("topic"), 180); String why = text(item.path("why"), 400);
            List<String> points = strings(item.path("reviewPoints"), 4, 350);
            if (!topic.isBlank()) topics.add(new Topic(topic, why, points));
            if (topics.size() == 5) break;
        }
        return new RevisionGuide(profile.isBlank() ? defaultProfile(resume) : profile, topics,
                strings(node.path("likelyQuestions"), 8, 450), strings(node.path("finalChecklist"), 6, 350));
    }

    private RevisionGuide fallback(Resume resume) {
        String role = resume.getJobSearchRole() == null || resume.getJobSearchRole().isBlank() ? "your documented role" : resume.getJobSearchRole();
        List<Topic> topics = List.of(
                new Topic("Role fundamentals", "Be ready to explain the processes, tools, and standards named in your resume.", List.of("Review each listed responsibility in your own words.", "Prepare one truthful example for each major responsibility.")),
                new Topic("Evidence and outcomes", "Interviewers will probe the impact behind your work history.", List.of("Recall scope, volume, quality, safety, time, or efficiency evidence.", "Separate your individual contribution from team work.")),
                new Topic("Professional judgment", "Prepare to discuss how you followed procedures, solved issues, and worked safely or collaboratively.", List.of("Review the relevant SOPs, controls, or quality checks from your work.", "Prepare one challenge and the factual action you took.")));
        return new RevisionGuide("Revision guide for " + role + ".", topics,
                List.of("Walk me through your most relevant recent responsibility.", "What process or standard did you follow and why?", "Describe a challenge from your resume and your specific action.", "Which skill in your resume would you like to demonstrate first?"),
                List.of("Re-read every line of your resume before the interview.", "Prepare short STAR examples using only true evidence.", "Know the target company, role, and job requirements.", "Prepare two thoughtful questions for the interviewer."));
    }

    private void write(Writer w, RevisionGuide guide) throws IOException {
        w.header("PREPLINE INTERVIEW REVISION GUIDE");
        w.heading("Profile focus"); w.paragraph(guide.profileSummary());
        w.heading("High-priority revision topics");
        for (Topic topic : guide.topics()) { w.boldLine(topic.topic()); if (!topic.why().isBlank()) w.paragraph(topic.why()); for (String point : topic.reviewPoints()) w.bullet(point); }
        w.heading("Likely interview questions"); for (String question : guide.questions()) w.bullet(question);
        w.heading("15-minute final checklist"); for (String item : guide.checklist()) w.bullet(item);
        w.footer("Prepared from your uploaded resume. Validate every answer against your real experience.");
    }

    private String defaultProfile(Resume r) { return "Focused interview revision for " + (r.getJobSearchRole() == null || r.getJobSearchRole().isBlank() ? "your uploaded resume" : r.getJobSearchRole()) + "."; }
    private String text(JsonNode n,int max){String x=n.asText("").replaceAll("\\s+"," ").trim();return x.length()>max?x.substring(0,max):x;}
    private List<String> strings(JsonNode n,int max,int maxLen){if(!n.isArray())return List.of();List<String> out=new ArrayList<>();for(JsonNode x:n){String s=text(x,maxLen);if(!s.isBlank()&&!out.contains(s))out.add(s);if(out.size()==max)break;}return List.copyOf(out);}
    private String filename(String n){String b=n==null?"resume":n.replaceAll("(?i)\\.(pdf|docx)$","").replaceAll("[^A-Za-z0-9._ -]","_");return (b.isBlank()?"resume":b)+"_Interview_Revision_Guide.pdf";}

    private static final class Writer implements AutoCloseable {
        private final PDDocument pdf; private PDPageContentStream c; private float y; private static final float L=52,R=52,B=50;
        Writer(PDDocument pdf)throws IOException{this.pdf=pdf;page();}
        void page()throws IOException{if(c!=null)c.close();PDPage p=new PDPage(PDRectangle.A4);pdf.addPage(p);c=new PDPageContentStream(pdf,p);float h=p.getMediaBox().getHeight();c.setStrokingColor(new Color(112,97,202));c.setLineWidth(1);c.addRect(28,28,p.getMediaBox().getWidth()-56,h-56);c.stroke();y=h-55;}
        void header(String t)throws IOException{c.setNonStrokingColor(new Color(28,40,91));c.addRect(29,PDRectangle.A4.getHeight()-128,PDRectangle.A4.getWidth()-58,99);c.fill();line(t,BOLD,16,Color.WHITE,L+15,y);y-=64;}
        void heading(String t)throws IOException{space(10);ensure(24);c.setNonStrokingColor(new Color(236,233,255));c.addRect(L,y-14,PDRectangle.A4.getWidth()-L-R,20);c.fill();line(t.toUpperCase(),BOLD,10,new Color(70,57,150),L+10,y-1);y-=24;}
        void boldLine(String t)throws IOException{wrap(t,BOLD,10,new Color(25,33,64),0,4);}
        void paragraph(String t)throws IOException{wrap(t,REGULAR,9.5f,new Color(65,75,100),0,5);}
        void bullet(String t)throws IOException{wrap("- "+t,REGULAR,9.5f,new Color(25,33,64),8,3);}
        void footer(String t)throws IOException{space(8);wrap(t,REGULAR,8,new Color(100,105,125),0,0);}
        void wrap(String t,PDFont f,float sz,Color col,float indent,float after)throws IOException{StringBuilder line=new StringBuilder();float max=PDRectangle.A4.getWidth()-L-R-indent;for(String word:safe(t).split("\\s+")){String next=line.isEmpty()?word:line+" "+word;if(f.getStringWidth(next)/1000*sz>max&&!line.isEmpty()){ensure(sz+4);line(line.toString(),f,sz,col,L+indent,y);y-=sz+4;line=new StringBuilder(word);}else line=new StringBuilder(next);}if(!line.isEmpty()){ensure(sz+4);line(line.toString(),f,sz,col,L+indent,y);y-=sz+4;}y-=after;}
        void line(String t,PDFont f,float sz,Color col,float x,float base)throws IOException{c.beginText();c.setFont(f,sz);c.setNonStrokingColor(col);c.newLineAtOffset(x,base);c.showText(safe(t));c.endText();}
        void space(float s)throws IOException{ensure(s);y-=s;}void ensure(float h)throws IOException{if(y-h<B)page();}String safe(String s){return s.replace('•','-').replace('–','-').replace('—','-').replace('’','\'').replaceAll("[^\\x20-\\x7E]","?");}public void close()throws IOException{if(c!=null)c.close();}
    }
    private record Topic(String topic,String why,List<String> reviewPoints){}
    private record RevisionGuide(String profileSummary,List<Topic> topics,List<String> questions,List<String> checklist){boolean useful(){return !topics.isEmpty()||!questions.isEmpty();}}
    public record RevisionFile(String filename,byte[] content){}
}
