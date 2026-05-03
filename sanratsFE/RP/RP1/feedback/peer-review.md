Comments

Title;
Change Paper Title in order align with all the components. Also i dont think cross layer validation part is necessary for the title. Because this is a system design / architecture. Shall we find a more accurate and straight forward paper name? I think we should refer more paper titles for this. 

Change back to annotation driven. Else all the content in the paper should be changed

Abstract;
shall we tell customers instead of organizations? 
I think we should entirely remove about this fallback mechasim. Because having a fallback mechanism means it will give a separate output than what we expected. This is a bad approach for enterprise level application.

Rest of paper;
Lets revisit about fallback policies

“before they reach the backend services”
 [IP1]Instead of this shall tell something like cross layer? I feel like repetition word in here otherwise

“creating fragile interdependencies across deployment pipelines “

 [IP1]If we want we can add more technical content in here. E.g. : where features counts we can’t do production deployements smoothly. We have to run multiple migration (DML migrations) in order to support new features. (im not pretty sure how to add this point just a suggestion)

“tenant without any hardcoded “

 [IP1]This is also repetition word

“ This paper addresses this gap through a unified approach that uses a single binding registry to orchestrate the full customization lifecycle.”

 [IP1]Are we really focus on unified Architecture? Telling this feels like we didn’t do much work just assembling staff from here and there. I noticed this in couple of times now

“, (2) the backend resolves it to identify which service to invoke when an annotated method is intercepted” ,

 [Wi1]+ according to which execution mode

“BEFORE executes the customization first, optionally skipping the default (Before advice)”

 [Wi1]No skipping happens in BEFORE. First some customized method will be executed and then the default method will be executed. This is like an input enrichment. Ex: The parameters coming from the frontend will be modified from the customization and passed to the default method.

in related work, directly names have been used to refer past publishes. is that the usual way. ive seen they say just research has shown etc. better if we can go that way. 

refernces seem okay. but is that all. i feel like we re missing a lot. 


Table 1;
This is the metric:
If-else statements in Service files:
Before - 153
After - 0

A.     Conditional Elimination
Change this accordingly


services (5 dispatch blocks with 15 branches reduced to 5 declarative @ExtensionPoint anno- tations)”

 [Wi1]Change this accordingly


Fig 1; is it accurate. Shouldn’t middleare be in middle and fe and BE in either ends?

Fig 2 can we make it more clear. Why is the formulas in the middle . Any crystal clearer way?

Updated emails;
mail@rivin.me
thusalapi@gmail.com
sachilaawandya@gmail.com
shehanwickramasooriya05@gmail.com
samantha.t@sliit.lk
dharshana.k@sliit.lk