package com.fitness.aiservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
@RequiredArgsConstructor
public class ActivityAIService {

    private final GeminiService geminiService;

    public Recommendation generateRecommendation(Activity activity) {

        String prompt = createPromptForActivity(activity);
        String aiResponse = geminiService.getAnswer(prompt);
        log.info("RESPONSE FROM AI: {}", aiResponse);
        return processAiResponse(activity, aiResponse);

    }

    private Recommendation processAiResponse(Activity activity, String aiResponse) {
        try {
            ObjectMapper mapper = new ObjectMapper();

            JsonNode rootNode = mapper.readTree(aiResponse);
            JsonNode textNode = rootNode.path("candidates")
                    .get(0)
                    .path("content")
                    .path("parts")
                    .get(0)
                    .path("text");

            String jsonContent = textNode.asText()
                    .replaceAll("```json\\n", "")
                    .replaceAll("\\n```", "")
                    .trim();

          //  log.info("PARSED RESPONSE FROM AI: {}", jsonContent);
            JsonNode analysisJson = mapper.readTree(jsonContent);
            JsonNode analysisNode = analysisJson.path("analysis");

            StringBuilder fullAnalysis=new StringBuilder();
            addAnalysisSection(fullAnalysis,analysisNode,"overall","Overall :");
            addAnalysisSection(fullAnalysis,analysisNode,"pace","Pace :");
            addAnalysisSection(fullAnalysis,analysisNode,"heartRate","Heart Rate :");
            addAnalysisSection(fullAnalysis,analysisNode,"caloriesBurned","Calories :");

            List<String> improvements= extractImprovements(analysisJson.path("improvements"));
            List<String> suggestions= extractSuggestions(analysisJson.path("suggestions"));
            List<String> safety = extractSafetyGuidlines(analysisJson.path("safety"));

            return Recommendation.builder()
                    .activityId(activity.getId())
                    .userId(activity.getUserId())
                    .activityType(activity.getType())
                    .recommendation(fullAnalysis.toString().trim())
                    .improvements(improvements)
                    .suggestions(suggestions)
                    .safety(safety)
                    .createdAt(LocalDateTime.now())
                    .build();

        } catch (Exception e) {
           e.printStackTrace();
           return  createDefaultRecommendation(activity);
        }
    }

    private Recommendation createDefaultRecommendation(Activity activity) {
        return Recommendation.builder()
                .activityId(activity.getId())
                .userId(activity.getUserId())
                .activityType(activity.getType())
                .recommendation("Unable to generate detailed analysis")
                .improvements(Collections.singletonList("Continue with your current routine"))
                .suggestions(Collections.singletonList("Consider consulting a fitness professional"))
                .safety(Arrays.asList(
                        "Always warm p before exercise",
                        "Stay hydrated",
                        "Listen to your body"

                ))
                .createdAt(LocalDateTime.now())
                .build();
    }

    private List<String> extractSafetyGuidlines(JsonNode safetyNode) {
        List<String> safety = new ArrayList<>();
        if(safetyNode.isArray()) {
            safetyNode.forEach(item -> safety.add(item.asText()));
        }
        return safety.isEmpty() ?
                Collections.singletonList("Follow general safety guidelines") :
                safety;
    }

    private List<String> extractSuggestions(JsonNode suggestionsNode) {
        List<String> suggestions = new ArrayList<>();
        if(suggestionsNode.isArray()){
            suggestionsNode.forEach(suggestion -> {
                String workout = suggestion.path("workout").asText();
                String description = suggestion.path("description").asText();
                suggestions.add(String.format("%s: %s",workout,description));
            });
        }
        return suggestions.isEmpty() ?
                Collections.singletonList("No specific suggestions provided"):
                suggestions;
    }

    private List<String> extractImprovements(JsonNode improvementsNode) {
        List<String> improvements= new ArrayList<>();
        if(improvementsNode.isArray()){
            improvementsNode.forEach(improvement -> {
                String area = improvement.path("area").asText();
                String detail = improvement.path("recommendation").asText();
                improvements.add(String.format("%s: %s",area,detail));
            });
        }
        return improvements.isEmpty() ?
                Collections.singletonList("No specific improvements provided"):
                improvements;

    }

    private void addAnalysisSection(StringBuilder fullAnalysis, JsonNode analysisNode, String key, String prefix) {
        if(!analysisNode.path(key).isMissingNode()){
            fullAnalysis.append(prefix)
                    .append(analysisNode.path(key).asText())
                    .append("\n\n");
        }

    }

    private String createPromptForActivity(Activity activity) {
        return String.format(
                """
                You are a professional fitness coach and data-driven performance analyst.
        
                Analyze the following fitness activity and return a response in the EXACT JSON format shown below.
                Do not add extra fields, explanations, or text outside the JSON.
        
                REQUIRED JSON FORMAT:
                {
                  "analysis": {
                    "overall": "Overall performance analysis",
                    "pace": "Pace or intensity analysis (if applicable)",
                    "heartRate": "Heart rate analysis based on available data",
                    "caloriesBurned": "Calories burned efficiency analysis"
                  },
                  "improvements": [
                    {
                      "area": "Specific improvement area",
                      "recommendation": "Clear and actionable recommendation"
                    }
                  ],
                  "suggestions": [
                    {
                      "workout": "Recommended next workout",
                      "description": "Detailed description of the workout and its benefits"
                    }
                  ],
                  "safety": [
                    "Safety guideline or caution point",
                    "Another safety consideration if relevant"
                  ]
                }
        
                ACTIVITY DATA:
                - Activity Type: %s
                - Duration: %d minutes
                - Calories Burned: %d kcal
                - Additional Metrics: %s
        
                Focus on performance evaluation, improvement opportunities, next workout suggestions,
                and safety considerations.
                Ensure the output strictly follows the JSON format above.
                """,
                activity.getType(),
                activity.getDuration(),
                activity.getCaloriesBurned(),
                activity.getAdditionalMetrics() != null
                        ? activity.getAdditionalMetrics().toString()
                        : "Not provided"
        );
    }
}
