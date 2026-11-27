package ua.naochno.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class CurriculumTest {
    @Test public void everySubjectHasVerifiedTopicsForGradesSevenToEleven(){
        for(Curriculum.Subject subject:Curriculum.Subject.values()) for(int grade=7;grade<=11;grade++) {
            assertFalse(subject+" "+grade,Curriculum.topics(subject,grade).isEmpty());
            assertTrue(subject.source.startsWith("https://mon.gov.ua/"));
        }
    }
    @Test public void officialChemistryAndPhysicsOrderIsPreserved(){
        assertEquals("Хімія. Перші кроки",Curriculum.topics(Curriculum.Subject.CHEMISTRY,7).get(0));
        assertEquals("Будова атома та атомного ядра",Curriculum.topics(Curriculum.Subject.PHYSICS,9).get(4));
        assertEquals(14,Curriculum.topics(Curriculum.Subject.BIOLOGY,7).size());
        assertEquals(5,Curriculum.topicNumber(Curriculum.Subject.BIOLOGY,11,0));
    }
    @Test public void unavailableYearsDoNotInventTopics(){
        for(Curriculum.Subject subject:Curriculum.Subject.values()) {
            assertTrue(Curriculum.topics(subject,6).isEmpty());
            assertTrue(Curriculum.topics(subject,12).isEmpty());
        }
    }
}
